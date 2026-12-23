package library.desktop;

import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import library.Book;
import library.Library;
import library.Member;
import library.XmlLibraryStorage;

/** A small fictional collection for exploring the desktop application. */
final class SampleLibrary {
    private record SampleBook(String title, String author, String category, int color) { }

    private static final SampleBook[] BOOKS = {
        new SampleBook("The Mapmaker's Garden", "Nora Saleh", "Fiction", 0x24543F),
        new SampleBook("Reading the Night Sky", "Leila Mansour", "Science", 0x24345B),
        new SampleBook("Designing Clear Interfaces", "Adam Haddad", "Design", 0x693E43),
        new SampleBook("The Story of Numbers", "Maya Nasser", "Mathematics", 0x4B3975),
        new SampleBook("Small Machines", "Sami Khalil", "Engineering", 0x2D5664),
        new SampleBook("A City by the Sea", "Lina Darwish", "History", 0x794630),
        new SampleBook("The Quiet Workshop", "Karim Saad", "Craft", 0x52603A),
        new SampleBook("Patterns in Nature", "Yara Hamdan", "Science", 0x375844),
        new SampleBook("Practical Java", "Rami Farah", "Computing", 0x3F496D),
        new SampleBook("The Olive Road", "Hana Amin", "Travel", 0x66552E)
    };

    private static final String[][] MEMBERS = {
        {"Amal", "Karam"}, {"Omar", "Darwish"}, {"Nour", "Haddad"}, {"Mira", "Saleh"},
        {"Tarek", "Nasser"}, {"Rana", "Khalil"}, {"Ziad", "Hamdan"}, {"Dalia", "Saad"},
        {"Jad", "Mansour"}, {"Layan", "Farah"}
    };

    private SampleLibrary() { }

    static Library open(DesktopFiles files, Path target) throws IOException {
        if (!Files.notExists(target, LinkOption.NOFOLLOW_LINKS)) {
            return XmlLibraryStorage.load(target);
        }
        if (!Files.notExists(files.backupPath(target), LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("The library file is missing. Use Settings > Load backup to recover it.");
        }

        Files.createDirectories(target.toAbsolutePath().getParent());
        Library library = new Library(2000, 2000);
        for (String[] name : MEMBERS) {
            library.addMember(new Member(name[0], name[1]));
        }
        for (SampleBook example : BOOKS) {
            Book book = new Book(example.title(), example.author());
            library.addItem(book);
            library.setBookCategory(book.getItemID(), example.category());
            files.writeCover(target, book.getItemID(), render(example));
        }
        XmlLibraryStorage.save(library, target);
        return library;
    }

    private static BufferedImage render(SampleBook book) {
        int width = 300;
        int height = 440;
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            Color base = new Color(book.color());
            graphics.setPaint(new GradientPaint(0, 0, base, width, height, base.darker()));
            graphics.fillRect(0, 0, width, height);
            Color cream = new Color(247, 239, 214);
            graphics.setColor(new Color(247, 239, 214, 90));
            graphics.drawRect(19, 19, width - 39, height - 39);
            graphics.drawOval(154, 264, 118, 118);
            graphics.drawOval(180, 290, 66, 66);
            graphics.setColor(cream);
            graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 17));
            graphics.drawString(book.category(), 37, 62);
            graphics.drawLine(37, 83, 87, 83);
            graphics.setFont(new Font(Font.SERIF, Font.BOLD, 34));
            drawTitle(graphics, book.title());
            graphics.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 19));
            graphics.drawString(book.author(), 37, 400);
        } finally {
            graphics.dispose();
        }
        return image;
    }

    private static void drawTitle(Graphics2D graphics, String title) {
        int y = 137;
        String line = "";
        for (String word : title.split(" ")) {
            String next = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && graphics.getFontMetrics().stringWidth(next) > 225) {
                graphics.drawString(line, 37, y);
                y += 42;
                line = word;
            } else {
                line = next;
            }
        }
        graphics.drawString(line, 37, y);
    }
}
