package library;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;

/** Explicit XML snapshots for a single thread and one writing process. */
public final class XmlLibraryStorage {
    private static final int MAX_FILE_BYTES = 5 * 1024 * 1024;

    private XmlLibraryStorage() {
    }

    public static void save(Library library, Path path) throws IOException {
        if (library == null || path == null) {
            throw new IOException("Library and storage path are required.");
        }
        LibrarySnapshot snapshot = library.snapshot();
        byte[] newBytes = encode(snapshot);
        parse(newBytes);
        Path target = path.toAbsolutePath().normalize();
        Path parent = target.getParent();
        if (parent == null || !Files.isDirectory(parent)) {
            throw new IOException("The storage parent directory must exist.");
        }
        byte[] oldBytes = null;
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
            oldBytes = readBounded(target);
            parse(oldBytes); // Never overwrite a malformed primary or change counters here.
        }
        Path newTemp = null;
        Path backupTemp = null;
        try {
            newTemp = Files.createTempFile(parent, ".librix-save-", ".tmp");
            Files.write(newTemp, newBytes);
            parse(readBounded(newTemp));
            if (oldBytes != null) {
                Path backup = target.resolveSibling(target.getFileName().toString() + ".bak");
                if (Files.exists(backup, LinkOption.NOFOLLOW_LINKS)
                        && !Files.isRegularFile(backup, LinkOption.NOFOLLOW_LINKS)) {
                    throw new IOException("The backup path must be a regular file.");
                }
                backupTemp = Files.createTempFile(parent, ".librix-backup-", ".tmp");
                Files.write(backupTemp, oldBytes);
                parse(readBounded(backupTemp));
                atomicReplace(backupTemp, backup);
                backupTemp = null;
            }
            atomicReplace(newTemp, target);
            newTemp = null;
        } finally {
            deleteTemp(newTemp);
            deleteTemp(backupTemp);
        }
    }

    /** Returns a new library. Failed parsing leaves process ID counters unchanged. */
    public static Library load(Path path) throws IOException {
        return load(path, Clock.systemUTC());
    }

    public static Library load(Path path, Clock clock) throws IOException {
        if (path == null || clock == null) {
            throw new IOException("A storage path and clock are required.");
        }
        return Library.restore(parse(readBounded(path)), clock);
    }

    private static void atomicReplace(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException exception) {
            throw new IOException("Atomic file replacement is unavailable; save was not completed.", exception);
        }
    }

    private static void deleteTemp(Path path) {
        if (path != null) {
            try {
                Files.deleteIfExists(path);
            } catch (IOException ignored) {
                // Best-effort temporary-file cleanup must not hide the save failure.
            }
        }
    }

    private static byte[] readBounded(Path path) throws IOException {
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Storage path is not an existing regular file: " + path);
        }
        if (Files.size(path) > MAX_FILE_BYTES) {
            throw new IOException("XML snapshot exceeds the 5 MiB file limit.");
        }
        try (InputStream input = Files.newInputStream(path)) {
            byte[] bytes = input.readNBytes(MAX_FILE_BYTES + 1);
            if (bytes.length > MAX_FILE_BYTES) {
                throw new IOException("XML snapshot exceeds the 5 MiB file limit.");
            }
            return bytes;
        }
    }

    private static DocumentBuilder builder() throws ParserConfigurationException {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        DocumentBuilder builder = factory.newDocumentBuilder();
        builder.setEntityResolver((publicID, systemID) -> {
            throw new SAXException("External XML entities are forbidden.");
        });
        builder.setErrorHandler(new DefaultHandler() {
            @Override
            public void error(SAXParseException exception) throws SAXException {
                throw exception;
            }

            @Override
            public void fatalError(SAXParseException exception) throws SAXException {
                throw exception;
            }
        });
        return builder;
    }

    private static LibrarySnapshot parse(byte[] bytes) throws IOException {
        if (bytes.length > MAX_FILE_BYTES) {
            throw new IOException("XML snapshot exceeds the 5 MiB file limit.");
        }
        try {
            Document document = builder().parse(new ByteArrayInputStream(bytes));
            Element root = document.getDocumentElement();
            for (Node node = document.getFirstChild(); node != null; node = node.getNextSibling()) {
                if (node != root) {
                    throw new IOException("Unexpected content outside the snapshot root.");
                }
            }
            expectName(root, "librarySnapshot");
            String version = root.getAttribute("version");
            if (!version.matches("[1-6]")) {
                throw new IOException("Unsupported XML snapshot schema version.");
            }
            boolean legacy = version.equals("1");
            boolean deadlines = Integer.parseInt(version) >= 3;
            boolean categories = Integer.parseInt(version) >= 5;
            boolean ratings = version.equals("6");
            if (legacy) {
                attributes(root, "version", "itemCapacity", "memberCapacity", "nextMemberID", "nextItemID");
            } else if (!deadlines) {
                attributes(root, "version", "itemCapacity", "memberCapacity", "nextMemberID", "nextItemID", "nextLoanID");
            } else {
                attributes(root, "version", "itemCapacity", "memberCapacity", "nextMemberID", "nextItemID",
                        "nextLoanID", "loanPeriodDays", "deadlineZone");
                if (!root.getAttribute("deadlineZone").equals(Loan.deadlineZone().getId())) {
                    throw new IOException("Deadline zone must be Asia/Beirut.");
                }
            }
            int itemCapacity = number(root, "itemCapacity");
            int memberCapacity = number(root, "memberCapacity");
            if (itemCapacity > LibrarySnapshot.MAX_CAPACITY || memberCapacity > LibrarySnapshot.MAX_CAPACITY) {
                throw new IOException("Snapshot array capacity exceeds 100000.");
            }
            List<Element> sections = children(root);
            if (sections.size() != (legacy ? 2 : 3)) {
                throw new IOException("Snapshot requires ordered members, items, and schema 2 loans.");
            }
            Element membersElement = sections.get(0);
            Element itemsElement = sections.get(1);
            expectName(membersElement, "members");
            expectName(itemsElement, "items");
            attributes(membersElement);
            attributes(itemsElement);
            List<Element> memberElements = children(membersElement);
            List<Element> itemElements = children(itemsElement);
            if (memberElements.size() > memberCapacity || itemElements.size() > itemCapacity) {
                throw new IOException("Snapshot record counts exceed array capacity.");
            }
            List<LibrarySnapshot.MemberData> members = new ArrayList<>();
            for (Element member : memberElements) {
                expectName(member, "member");
                attributes(member, "id");
                List<Element> fields = children(member);
                if (fields.size() != 2) {
                    throw new IOException("Member requires firstName and lastName.");
                }
                members.add(new LibrarySnapshot.MemberData(number(member, "id"),
                        text(fields.get(0), "firstName"), text(fields.get(1), "lastName")));
            }
            List<LibrarySnapshot.ItemData> items = new ArrayList<>();
            for (Element item : itemElements) {
                expectName(item, "item");
                attributes(item, "id", "type", "available");
                String type = item.getAttribute("type");
                if (!type.equals("base") && !type.equals("book") && !type.equals("magazine")) {
                    throw new IOException("Unknown item type: " + type);
                }
                String availability = item.getAttribute("available");
                if (!availability.equals("true") && !availability.equals("false")) {
                    throw new IOException("Availability must be true or false.");
                }
                List<Element> fields = children(item);
                if (fields.size() != (type.equals("base") ? 1 : categories && type.equals("book") ? 3 : 2)) {
                    throw new IOException("Item has missing or unexpected fields.");
                }
                String title = text(fields.get(0), "title");
                String detail = type.equals("base") ? null
                        : text(fields.get(1), type.equals("book") ? "author" : "issueDate");
                String category = type.equals("book") ? (categories ? text(fields.get(2), "category") : "") : null;
                items.add(new LibrarySnapshot.ItemData(number(item, "id"), type, title,
                        Boolean.parseBoolean(availability), detail, category));
            }
            List<Loan> loans = new ArrayList<>();
            if (!legacy) {
                Element loansElement = sections.get(2);
                expectName(loansElement, "loans");
                attributes(loansElement);
                List<Element> loanElements = children(loansElement);
                if (loanElements.size() > LibrarySnapshot.MAX_LOANS) {
                    throw new IOException("Loan history exceeds 100000 records.");
                }
                for (Element loan : loanElements) {
                    expectName(loan, "loan");
                    if (ratings) {
                        attributes(loan, "id", "memberID", "itemID", "loanPeriodDays", "rating");
                    } else if (deadlines) {
                        attributes(loan, "id", "memberID", "itemID", "loanPeriodDays");
                    } else {
                        attributes(loan, "id", "memberID", "itemID");
                    }
                    List<Element> fields = children(loan);
                    if (fields.size() != (deadlines ? 5 : 4)) {
                        throw new IOException("Loan requires ordered timestamps, deadline when schema 3, and captured names/title.");
                    }
                    String borrowedAt = text(fields.get(0), "borrowedAt");
                    String returnedAt = text(fields.get(1), "returnedAt");
                    if (borrowedAt == null) {
                        throw new IOException("Loan borrowing timestamp is required.");
                    }
                    String dueDate = deadlines ? text(fields.get(2), "dueDate") : null;
                    int snapshotOffset = deadlines ? 3 : 2;
                    loans.add(new Loan(number(loan, "id"), number(loan, "memberID"),
                            number(loan, "itemID"), Instant.parse(borrowedAt),
                            returnedAt == null ? null : Instant.parse(returnedAt),
                            text(fields.get(snapshotOffset), "memberNameSnapshot"),
                            text(fields.get(snapshotOffset + 1), "itemTitleSnapshot"),
                            dueDate == null ? null : LocalDate.parse(dueDate),
                            deadlines ? number(loan, "loanPeriodDays") : 0,
                            ratings ? number(loan, "rating") : 0));
                }
            }
            LibrarySnapshot snapshot = new LibrarySnapshot(Integer.parseInt(version), itemCapacity, memberCapacity,
                    number(root, "nextMemberID"), number(root, "nextItemID"),
                    legacy ? 1 : number(root, "nextLoanID"), deadlines ? number(root, "loanPeriodDays") : 7,
                    members, items, loans);
            // Legacy availability is valid backup evidence even when public migration must reject it.
            snapshot.validate(!legacy);
            return snapshot;
        } catch (ParserConfigurationException | SAXException | IllegalArgumentException | DateTimeException exception) {
            throw new IOException("Invalid or unsupported XML snapshot.", exception);
        }
    }

    private static void expectName(Element element, String name) throws IOException {
        if (!element.getTagName().equals(name)) {
            throw new IOException("Expected XML element: " + name);
        }
    }

    private static void attributes(Element element, String... names) throws IOException {
        Set<String> expected = new HashSet<>(Arrays.asList(names));
        NamedNodeMap attributes = element.getAttributes();
        if (attributes.getLength() != expected.size()) {
            throw new IOException("Missing or unexpected attributes on " + element.getTagName());
        }
        for (int i = 0; i < attributes.getLength(); i++) {
            if (!expected.contains(attributes.item(i).getNodeName())) {
                throw new IOException("Unexpected XML attribute.");
            }
        }
    }

    private static List<Element> children(Element element) throws IOException {
        List<Element> children = new ArrayList<>();
        for (Node child = element.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child.getNodeType() == Node.ELEMENT_NODE) {
                children.add((Element) child);
            } else if (child.getNodeType() != Node.TEXT_NODE || !child.getNodeValue().trim().isEmpty()) {
                throw new IOException("Unexpected content in " + element.getTagName());
            }
        }
        return children;
    }

    private static int number(Element element, String name) throws IOException {
        String value = element.getAttribute(name);
        if (!value.matches("0|[1-9][0-9]*")) {
            throw new IOException("Invalid integer XML attribute: " + name);
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw new IOException("XML integer is out of range: " + name, exception);
        }
    }

    private static String text(Element element, String name) throws IOException {
        expectName(element, name);
        boolean isNull = element.hasAttribute("null");
        attributes(element, isNull ? new String[] {"null"} : new String[0]);
        if (isNull && !element.getAttribute("null").equals("true")) {
            throw new IOException("The null marker must be true.");
        }
        StringBuilder value = new StringBuilder();
        for (Node child = element.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child.getNodeType() != Node.TEXT_NODE && child.getNodeType() != Node.CDATA_SECTION_NODE) {
                throw new IOException("Text fields cannot contain child elements or other XML nodes.");
            }
            value.append(child.getNodeValue());
        }
        if (isNull && value.length() != 0) {
            throw new IOException("Null fields cannot contain text.");
        }
        return isNull ? null : value.toString();
    }

    private static byte[] encode(LibrarySnapshot snapshot) throws IOException {
        snapshot.validate();
        try {
            Document document = builder().newDocument();
            Element root = document.createElement("librarySnapshot");
            document.appendChild(root);
            root.setAttribute("version", "6");
            root.setAttribute("itemCapacity", Integer.toString(snapshot.itemCapacity));
            root.setAttribute("memberCapacity", Integer.toString(snapshot.memberCapacity));
            root.setAttribute("nextMemberID", Integer.toString(snapshot.nextMemberID));
            root.setAttribute("nextItemID", Integer.toString(snapshot.nextItemID));
            root.setAttribute("nextLoanID", Integer.toString(snapshot.nextLoanID));
            root.setAttribute("loanPeriodDays", Integer.toString(snapshot.loanPeriodDays));
            root.setAttribute("deadlineZone", Loan.deadlineZone().getId());
            Element members = document.createElement("members");
            root.appendChild(members);
            for (LibrarySnapshot.MemberData data : snapshot.members) {
                Element member = document.createElement("member");
                member.setAttribute("id", Integer.toString(data.id));
                members.appendChild(member);
                appendText(document, member, "firstName", data.firstName);
                appendText(document, member, "lastName", data.lastName);
            }
            Element items = document.createElement("items");
            root.appendChild(items);
            for (LibrarySnapshot.ItemData data : snapshot.items) {
                Element item = document.createElement("item");
                item.setAttribute("id", Integer.toString(data.id));
                item.setAttribute("type", data.type);
                item.setAttribute("available", Boolean.toString(data.available));
                items.appendChild(item);
                appendText(document, item, "title", data.title);
                if (!data.type.equals("base")) {
                    appendText(document, item, data.type.equals("book") ? "author" : "issueDate", data.detail);
                }
                if (data.type.equals("book")) {
                    appendText(document, item, "category", data.category);
                }
            }
            Element loans = document.createElement("loans");
            root.appendChild(loans);
            for (Loan data : snapshot.loans) {
                Element loan = document.createElement("loan");
                loan.setAttribute("id", Integer.toString(data.getLoanID()));
                loan.setAttribute("memberID", Integer.toString(data.getMemberID()));
                loan.setAttribute("itemID", Integer.toString(data.getItemID()));
                loan.setAttribute("loanPeriodDays", Integer.toString(data.getLoanPeriodDays()));
                loan.setAttribute("rating", Integer.toString(data.getRating()));
                loans.appendChild(loan);
                appendText(document, loan, "borrowedAt", data.getBorrowedAt().toString());
                appendText(document, loan, "returnedAt", data.getReturnedAt() == null
                        ? null : data.getReturnedAt().toString());
                appendText(document, loan, "dueDate", data.getDueDate() == null ? null : data.getDueDate().toString());
                appendText(document, loan, "memberNameSnapshot", data.getMemberNameSnapshot());
                appendText(document, loan, "itemTitleSnapshot", data.getItemTitleSnapshot());
            }
            TransformerFactory factory = TransformerFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
            Transformer transformer = factory.newTransformer();
            transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
            transformer.setOutputProperty(OutputKeys.INDENT, "no");
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            transformer.transform(new DOMSource(document), new StreamResult(output));
            if (output.size() > MAX_FILE_BYTES) {
                throw new IOException("XML snapshot exceeds the 5 MiB file limit.");
            }
            return output.toByteArray();
        } catch (ParserConfigurationException | TransformerException | IllegalArgumentException exception) {
            throw new IOException("Unable to encode the XML snapshot.", exception);
        }
    }

    private static void appendText(Document document, Element parent, String name, String value) {
        Element field = document.createElement(name);
        parent.appendChild(field);
        if (value == null) {
            field.setAttribute("null", "true");
        } else {
            field.appendChild(document.createTextNode(value));
        }
    }
}
