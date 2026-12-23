import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import javax.imageio.ImageIO;
import library.desktop.DesktopFiles;
import library.Book;
import library.Library;
import library.XmlLibraryStorage;

public class DesktopFilesChecks {
    private static int checks;

    private static void check(boolean expected, String message) {
        if (!expected) throw new AssertionError(message);
        checks++;
    }

    @FunctionalInterface
    private interface Action {
        void run() throws IOException;
    }

    private static void expectFailure(Action action, String message) {
        try {
            action.run();
            throw new AssertionError(message);
        } catch (IOException expected) {
            checks++;
        }
    }

    public static void main(String[] args) throws IOException {
        Path data = Path.of(args[0]);
        DesktopFiles files = new DesktopFiles(data);
        char[] password = "example-only-987".toCharArray();
        try {
            check(!files.hasAccount(), "Fresh data has no account");
            expectFailure(() -> files.createAccount(" ", password), "Empty username accepted");
            files.createAccount(" librarian ", password);
            check(files.hasAccount(), "Account not saved");
            check(new DesktopFiles(data).authenticate("librarian", password), "Saved account rejected");
            check(!files.authenticate("other", password), "Wrong username accepted");
            check(!files.authenticate("librarian", "incorrect".toCharArray()), "Wrong password accepted");
            check(!Files.readString(data.resolve("librarian.account")).contains(new String(password)), "Plaintext password stored");
            expectFailure(() -> files.createAccount("another", password), "First account overwritten");
            DesktopFiles second = new DesktopFiles(data.resolve("another"));
            second.createAccount("librarian", password);
            check(!Files.readString(second.defaultLibraryPath().resolveSibling("librarian.account"))
                    .equals(Files.readString(data.resolve("librarian.account"))), "Salt reused across accounts");
        } finally {
            Arrays.fill(password, '\0');
        }
        check(!files.isDarkMode(), "Default theme");
        files.setDarkMode(true);
        check(new DesktopFiles(data).isDarkMode(), "Dark mode not persisted");
        files.setDarkMode(false);
        check(!new DesktopFiles(data).isDarkMode(), "Light mode not persisted");

        Path library = files.defaultLibraryPath();
        Path cover = data.resolve("original.png");
        ImageIO.write(new BufferedImage(80, 40, BufferedImage.TYPE_INT_RGB), "png", cover.toFile());
        check(files.loadCover(library, 1, 40, 40) == null, "Missing cover should use placeholder");
        files.importCover(library, 1, cover);
        var preview = files.loadCover(library, 1, 40, 40);
        check(preview.getIconWidth() == 40 && preview.getIconHeight() == 20, "Cover aspect ratio changed");
        check(files.loadCover(data.resolve("another.xml"), 1, 40, 40) == null, "Different catalogs share cover IDs");
        files.removeCover(library, 1);
        check(files.loadCover(library, 1, 40, 40) == null, "Cover still present");

        Path report = data.resolve("report.csv");
        files.exportCsv(report, List.of("Author", "Title"), List.of(
                List.of("=SUM(1)", "A, \"quoted\" title"), List.of("Élodie", "A\nB")));
        String csv = Files.readString(report);
        check(csv.contains("\"'=SUM(1)\""), "Spreadsheet formula left active");
        check(csv.contains("\"A, \"\"quoted\"\" title\"") && csv.contains("A\nB") && csv.contains("Élodie"),
                "CSV quoting or Unicode lost");
        expectFailure(() -> files.exportCsv(report, List.of("A", "B"), List.of(List.of("Invalid"))),
                "Malformed row accepted");
        check(Files.readString(report).equals(csv), "Failed export replaced a valid report");
        DesktopFiles fresh = new DesktopFiles(data.resolve("fresh-library"));
        Library seeded = fresh.openDefaultLibrary();
        check(seeded.getMembers().size() == 10, "Fresh default requires ten members");
        check(seeded.getItems().size() == 10 && seeded.getItems().stream().allMatch(Book.class::isInstance),
                "Fresh default requires ten books");
        check(seeded.getLoanHistory().isEmpty(), "Samples should start without loans");
        for (var item : seeded.getItems()) {
            var icon = fresh.loadCover(fresh.defaultLibraryPath(), item.getItemID(), 150, 220);
            check(icon != null && icon.getIconWidth() == 150 && icon.getIconHeight() == 220,
                    "Every sample book needs a cover");
        }
        seeded.deleteItem(seeded.getItems().get(0).getItemID());
        XmlLibraryStorage.save(seeded, fresh.defaultLibraryPath());
        byte[] existing = Files.readAllBytes(fresh.defaultLibraryPath());
        check(fresh.openDefaultLibrary().getItems().size() == 9, "Opening should not reseed a saved library");
        check(fresh.openSampleLibrary().getItems().size() == 10, "Separate sample dataset is available");
        check(Arrays.equals(existing, Files.readAllBytes(fresh.defaultLibraryPath())), "Sample changed primary dataset");
        Files.delete(fresh.defaultLibraryPath());
        expectFailure(fresh::openDefaultLibrary, "Missing primary with backup should ask for recovery");
        check(Files.notExists(fresh.defaultLibraryPath()), "Sample replaced missing primary despite backup");
        System.out.println("PASS: " + checks + " desktop file checks");
    }
}
