package library.desktop;

import java.awt.Graphics2D;
import library.Library;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.List;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.swing.ImageIcon;

public final class DesktopFiles {
    private static final int HASH_ROUNDS = 600_000;
    private static final int MAX_IMAGE_BYTES = 15 * 1024 * 1024;
    private static final long MAX_IMAGE_PIXELS = 20_000_000L;
    private final Path dataDirectory;

    public DesktopFiles(Path dataDirectory) {
        this.dataDirectory = dataDirectory.toAbsolutePath().normalize();
    }

    public Path defaultLibraryPath() {
        return dataDirectory.resolve("library.xml");
    }

    public Library openDefaultLibrary() throws IOException {
        return SampleLibrary.open(this, defaultLibraryPath());
    }

    public Path sampleLibraryPath() {
        return dataDirectory.resolve("sample-library.xml");
    }

    public Library openSampleLibrary() throws IOException {
        return SampleLibrary.open(this, sampleLibraryPath());
    }

    public Path backupPath(Path libraryFile) {
        return libraryFile.resolveSibling(libraryFile.getFileName() + ".bak");
    }

    private Path accountFile() {
        return dataDirectory.resolve("librarian.account");
    }

    public boolean hasAccount() throws IOException {
        Path file = accountFile();
        if (Files.notExists(file)) return false;
        if (!Files.isRegularFile(file)) throw new IOException("Cannot read the librarian account file.");
        return true;
    }

    public synchronized void createAccount(String username, char[] password) throws IOException {
        String accountName = username.strip();
        if (accountName.isEmpty() || accountName.length() > 80 || password.length < 8 || password.length > 256) {
            throw new IOException("Use a username of 1 to 80 characters and a password of 8 to 256 characters.");
        }
        if (hasAccount()) throw new IOException("The librarian account already exists.");
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        byte[] hash = derive(password, salt);
        try {
            Base64.Encoder encode = Base64.getEncoder();
            writeAtomic(accountFile(), file -> Files.write(file, List.of(
                    encode.encodeToString(accountName.getBytes(StandardCharsets.UTF_8)),
                    encode.encodeToString(salt), encode.encodeToString(hash)), StandardCharsets.UTF_8));
        } finally {
            Arrays.fill(hash, (byte) 0);
        }
    }

    public boolean authenticate(String username, char[] password) throws IOException {
        if (!hasAccount() || username.length() > 256 || password.length > 256) return false;
        Path file = accountFile();
        if (Files.size(file) > 4096) throw new IOException("The librarian account file is invalid.");
        List<String> fields = Files.readAllLines(file, StandardCharsets.UTF_8);
        if (fields.size() != 3) throw new IOException("The librarian account file is invalid.");
        try {
            Base64.Decoder decode = Base64.getDecoder();
            String storedName = new String(decode.decode(fields.get(0)), StandardCharsets.UTF_8);
            byte[] salt = decode.decode(fields.get(1));
            byte[] expected = decode.decode(fields.get(2));
            if (salt.length != 16 || expected.length != 32) {
                throw new IOException("The librarian account file is invalid.");
            }
            byte[] actual = derive(password, salt);
            try {
                return MessageDigest.isEqual(actual, expected) && storedName.equals(username.strip());
            } finally {
                Arrays.fill(actual, (byte) 0);
                Arrays.fill(expected, (byte) 0);
            }
        } catch (IllegalArgumentException e) {
            throw new IOException("The librarian account file is invalid.", e);
        }
    }

    public boolean isDarkMode() throws IOException {
        Path file = dataDirectory.resolve("theme.txt");
        if (Files.notExists(file)) return false;
        if (Files.size(file) > 32) throw new IOException("The saved theme is invalid.");
        return switch (Files.readString(file).strip()) {
            case "dark" -> true;
            case "light" -> false;
            default -> throw new IOException("The saved theme is invalid.");
        };
    }

    public void setDarkMode(boolean dark) throws IOException {
        writeAtomic(dataDirectory.resolve("theme.txt"), f -> Files.writeString(f, dark ? "dark" : "light"));
    }

    public void importCover(Path libraryFile, int itemId, Path imageFile) throws IOException {
        BufferedImage image = readImage(imageFile);
        writeCover(libraryFile, itemId, scaled(image, 1200, 1200));
    }

    void writeCover(Path libraryFile, int itemId, BufferedImage cover) throws IOException {
        writeAtomic(coverPath(libraryFile, itemId), f -> {
            if (!ImageIO.write(cover, "png", f.toFile())) throw new IOException("Could not write cover.");
        });
    }

    public ImageIcon loadCover(Path libraryFile, int itemId, int width, int height) throws IOException {
        Path file = coverPath(libraryFile, itemId);
        if (Files.notExists(file)) return null;
        if (width < 1 || height < 1 || width > 2400 || height > 2400) {
            throw new IOException("Cover preview dimensions are invalid.");
        }
        return new ImageIcon(scaled(readImage(file), width, height));
    }

    public void removeCover(Path libraryFile, int itemId) throws IOException {
        Files.deleteIfExists(coverPath(libraryFile, itemId));
    }

    public void exportCsv(Path file, List<String> headings, List<? extends List<?>> rows) throws IOException {
        writeAtomic(file, f -> {
            try (Writer writer = Files.newBufferedWriter(f, StandardCharsets.UTF_8)) {
                writeRow(writer, headings);
                for (List<?> row : rows) {
                    if (row.size() != headings.size()) throw new IOException("Report columns do not match.");
                    writeRow(writer, row);
                }
            }
        });
    }

    private static void writeRow(Writer writer, List<?> row) throws IOException {
        for (int index = 0; index < row.size(); index++) {
            if (index > 0) writer.write(',');
            Object value = row.get(index);
            String cell = value == null ? "" : value.toString();
            String trimmed = cell.stripLeading();
            if (value instanceof CharSequence && ((!trimmed.isEmpty() && "=+-@".indexOf(trimmed.charAt(0)) >= 0)
                    || (!cell.isEmpty() && "\t\r\n".indexOf(cell.charAt(0)) >= 0))) {
                cell = "'" + cell;
            }
            writer.write('"');
            writer.write(cell.replace("\"", "\"\""));
            writer.write('"');
        }
        writer.write("\r\n");
    }

    private Path coverPath(Path libraryFile, int itemId) throws IOException {
        if (itemId < 1) throw new IOException("Invalid cover item ID.");
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(
                    libraryFile.toAbsolutePath().normalize().toString().getBytes(StandardCharsets.UTF_8));
            return dataDirectory.resolve("covers").resolve(HexFormat.of().formatHex(digest)).resolve(itemId + ".png");
        } catch (GeneralSecurityException e) {
            throw new IOException("Cannot identify the cover folder.", e);
        }
    }

    private static BufferedImage readImage(Path file) throws IOException {
        if (!Files.isRegularFile(file) || Files.size(file) > MAX_IMAGE_BYTES) {
            throw new IOException("Choose a readable image of up to 15 MiB.");
        }
        try (ImageInputStream input = ImageIO.createImageInputStream(file.toFile())) {
            if (input == null) throw new IOException("Cannot open the cover image.");
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new IOException("Unsupported cover image.");
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width < 1 || height < 1 || (long) width * height > MAX_IMAGE_PIXELS) {
                    throw new IOException("Cover image exceeds 20 megapixels.");
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        }
    }

    private static BufferedImage scaled(BufferedImage source, int maxWidth, int maxHeight) {
        double scale = Math.min(1, Math.min((double) maxWidth / source.getWidth(),
                (double) maxHeight / source.getHeight()));
        int width = Math.max(1, (int) Math.round(source.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(source.getHeight() * scale));
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = result.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.drawImage(source, 0, 0, width, height, null);
        } finally {
            graphics.dispose();
        }
        return result;
    }

    private static byte[] derive(char[] password, byte[] salt) throws IOException {
        PBEKeySpec spec = new PBEKeySpec(password, salt, HASH_ROUNDS, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IOException("Password hashing is unavailable.", e);
        } finally {
            spec.clearPassword();
        }
    }

    @FunctionalInterface
    private interface FileWriter {
        void write(Path path) throws IOException;
    }

    private static void writeAtomic(Path file, FileWriter action) throws IOException {
        Path target = file.toAbsolutePath().normalize();
        Path parent = target.getParent();
        Files.createDirectories(parent);
        Path temporary = Files.createTempFile(parent, ".librix-", ".tmp");
        try {
            action.write(temporary);
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
