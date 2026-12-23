import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import javax.swing.*;
import library.desktop.DesktopFiles;
import library.*;
import library.ui.LibrixApp;

public class DesktopSmoke {
    public static void main(String[] args) throws Exception {
        Path data = Path.of(args[0]);
        DesktopFiles files = new DesktopFiles(data);
        char[] password = "smoke-password".toCharArray();
        files.createAccount("smoke-librarian", password);
        java.util.Arrays.fill(password, '\0');
        var beirut = java.time.ZoneId.of("Asia/Beirut");
        var now = java.time.ZonedDateTime.now(beirut);
        Library seed = new Library(10, 10, java.time.Clock.fixed(now.minusDays(8).toInstant(), beirut));
        Book seededBook = new Book("Smoke test book", "Test author");
        Member seededMember = new Member("Demo", "Librarian");
        seed.addItem(seededBook);
        seed.addMember(seededMember);
        seed.setBookCategory(seededBook.getItemID(), "Engineering");
        seed.borrowItem(seededMember.getMemberID(), seededBook.getItemID());
        seed.tryReturnItem(seededMember.getMemberID(), seededBook.getItemID(), 2);
        seed.borrowItem(seededMember.getMemberID(), seededBook.getItemID());
        seed.tryReturnItem(seededMember.getMemberID(), seededBook.getItemID());
        seed.borrowItem(seededMember.getMemberID(), seededBook.getItemID());
        int returningLoanID = seed.getActiveLoan(seededBook.getItemID()).getLoanID();
        Book designBook = new Book("Designing Interfaces", "Jenifer Tidwell");
        seed.addItem(designBook);
        seed.setBookCategory(designBook.getItemID(), "Engineering");
        Book algorithms = new Book("Introduction to Algorithms", "Thomas H. Cormen");
        seed.addItem(algorithms);
        seed.setBookCategory(algorithms.getItemID(), "Computer Science");
        Magazine magazine = new Magazine("IEEE Spectrum", "December 2026");
        seed.addItem(magazine);
        XmlLibraryStorage.save(seed, files.defaultLibraryPath());
        try {
            LibrixApp.main(new String[] {data.toString()});
            await(() -> visible(JPasswordField.class).size() > 0, "Sign-in password field");
            capture(data.resolve("signin-smoke.png"));
            onEdt(() -> {
                List<JTextField> fields = visible(JTextField.class);
                fields.stream().filter(field -> !(field instanceof JPasswordField)).findFirst().orElseThrow()
                        .setText("smoke-librarian");
                visible(JPasswordField.class).get(0).setText("smoke-password");
                button("sign in").doClick();
                return true;
            });
            await(() -> button("catalog") != null && button("members") != null && button("loans") != null,
                    "Main app navigation after sign-in");
            assertDashboard(4, 3, 1, 1, 1);
            onEdt(() -> { button("Catalog").doClick(); return true; });
            await(() -> cards("catalog-item-").stream().anyMatch(card -> "Smoke test book".equals(card.getAccessibleContext().getAccessibleName())), "Saved catalog cards loaded");
            await(DesktopSmoke::threeCatalogColumns, "Three catalog cards per row at default width");
            await(() -> visible(JLabel.class).stream().anyMatch(label ->
                    ("book-rating-" + designBook.getItemID()).equals(label.getName())
                            && "Unrated (0 ratings)".equals(label.getText())), "Unrated catalog book");
            capture(data.resolve("catalog-smoke.png"));
            onEdt(() -> {
                JFrame frame = mainFrame();
                frame.setSize(frame.getMinimumSize());
                frame.validate();
                return true;
            });
            await(DesktopSmoke::threeCatalogColumns, "Three catalog cards per row at minimum width");
            capture(data.resolve("catalog-minimum.png"));
            onEdt(() -> { button("Dashboard").doClick(); return true; });
            assertDashboard(4, 3, 1, 1, 1);
            await(() -> visible(JComponent.class).stream().anyMatch(component ->
                    "dashboard-borrow-chart".equals(component.getName()) &&
                            component.getAccessibleContext().getAccessibleDescription().contains(now.toLocalDate() + ": 0;")),
                    "Dashboard chart excludes loans older than seven Beirut dates");
            capture(data.resolve("dashboard-minimum.png"));
            onEdt(() -> { button("Catalog").doClick(); return true; });
            onEdt(() -> {
                JTextField search = visible(JTextField.class).get(0);
                if (!visible(JComboBox.class).isEmpty() || !visible(JTable.class).isEmpty()) throw new AssertionError("Catalog still exposes old dropdowns or table");
                search.setText("no such title");
                if (!cards("catalog-item-").isEmpty()) throw new AssertionError("Catalog card search did not filter");
                search.setText("Smoke test book");
                if (cards("catalog-item-").size()!=1) throw new AssertionError("Catalog card search did not restore match");
                search.setText("Magazine");
                if (cards("catalog-item-").size()!=1 || !"IEEE Spectrum".equals(cards("catalog-item-").get(0).getAccessibleContext().getAccessibleName())) throw new AssertionError("Catalog keyword search did not find magazine");
                search.setText("");
                visible(AbstractButton.class).stream().filter(button -> ("select-item-"+seededBook.getItemID()).equals(button.getName())).findFirst().orElseThrow().doClick();
                return true;
            });
            await(() -> button("Choose book cover") != null && button("Remove cover") != null && button("Close details") != null, "Inline cover actions in compact item details");
            capture(data.resolve("catalog-inline-details.png"));
            onEdt(() -> { button("Close details").doClick(); return true; });
            onEdt(() -> {
                button("Add item").doClick();
                return true;
            });
            await(() -> button("Add book") != null && button("Add magazine") != null, "Both catalog add actions");
            onEdt(() -> { MenuSelectionManager.defaultManager().clearSelectedPath(); return true; });
            onEdt(() -> {
                button("Members").doClick();
                if (cards("member-card-").size()!=1 || !visible(JTable.class).isEmpty()) throw new AssertionError("Member card redesign missing");
                visible(JTextField.class).get(0).setText("no member");
                if (!cards("member-card-").isEmpty()) throw new AssertionError("Member card search did not filter");
                visible(JTextField.class).get(0).setText("");
                button("View loans").doClick();
                if (visible(JLabel.class).stream().noneMatch(label -> label.getText()!=null && label.getText().contains("Smoke test book"))) throw new AssertionError("Inline member current loans missing");
                return true;
            });
            capture(data.resolve("members-smoke.png"));
            onEdt(() -> { button("Close loans").doClick(); return true; });
            onEdt(() -> {
                SwingUtilities.invokeLater(() -> button("Recommend books").doClick());
                return true;
            });
            await(() -> cards("recommendation-").size() == 2, "Available unread recommendations");
            onEdt(() -> {
                if (!("recommendation-" + designBook.getItemID()).equals(cards("recommendation-").getFirst().getName())) {
                    throw new AssertionError("The category match must appear first");
                }
                boolean reasonShown = visible(JTextArea.class).stream().anyMatch(label ->
                        ("recommendation-reason-" + designBook.getItemID()).equals(label.getName())
                                && label.getText().toLowerCase(java.util.Locale.ROOT).contains("engineering"));
                if (!reasonShown) throw new AssertionError("The category reason must be visible");
                JDialog dialog = visible(JDialog.class).stream()
                        .filter(window -> "Book recommendations".equals(window.getTitle())).findFirst().orElseThrow();
                captureComponent(dialog.getRootPane(), data.resolve("recommendations-smoke.png"));
                SwingUtilities.invokeLater(() -> visible(AbstractButton.class).stream()
                        .filter(view -> ("recommendation-view-" + designBook.getItemID()).equals(view.getName()))
                        .findFirst().orElseThrow().doClick());
                return true;
            });
            await(() -> button("Close details") != null && visible(JLabel.class).stream()
                    .anyMatch(label -> "Designing Interfaces".equals(label.getText())), "Recommendation opens the catalog item");
            onEdt(() -> { button("Close details").doClick(); return true; });
            for (String section : List.of("Dashboard", "Catalog", "Members", "Loans", "Reports", "Settings")) {
                onEdt(() -> {
                    AbstractButton navigation = button(section);
                    if (navigation == null) throw new AssertionError(section + " navigation missing");
                    navigation.doClick();
                    return true;
                });
            }
            capture(data.resolve("settings-smoke.png"));
            openBorrowPicker();
            captureDialog(data.resolve("borrow-picker-light.png"));
            onEdt(() -> {
                if (borrowItemControl(seededBook.getItemID()) != null
                        || borrowItemControl(designBook.getItemID()) == null
                        || borrowItemControl(magazine.getItemID()) == null || button("Borrow").isEnabled()) {
                    throw new AssertionError("Borrow picker must show available items only and require a selection");
                }
                button("Cancel").doClick();
                return true;
            });
            onEdt(() -> {
                button("Loans").doClick();
                JComboBox<?> view = visible(JComboBox.class).getFirst();
                if (!"All loans".equals(view.getSelectedItem())) throw new AssertionError("All loans should be the default");
                view.setSelectedItem("Active");
                JTable loanTable = visible(JTable.class).getFirst();
                if (!containsText(loanTable, "Smoke test book")) throw new AssertionError("Active loan missing");
                if (!containsText(loanTable, "10,000 LBP (estimate)")) {
                    throw new AssertionError("The overdue loan should show a one-day estimate");
                }
                loanTable.setRowSelectionInterval(0, 0);
                SwingUtilities.invokeLater(() -> button("Return selected").doClick());
                return true;
            });
            await(() -> namedButton("rating-star-4") != null, "Return book rating");
            onEdt(() -> {
                boolean showsFee = visible(JLabel.class).stream().anyMatch(label ->
                        "return-late-fee".equals(label.getName()) && label.getText().contains("10,000 LBP"));
                if (!showsFee) throw new AssertionError("Return dialog must preview the fee");
                namedButton("rating-star-4").doClick();
                JDialog dialog = visible(JDialog.class).stream()
                        .filter(window -> "Return book".equals(window.getTitle())).findFirst().orElseThrow();
                captureComponent(dialog.getRootPane(), data.resolve("return-rating.png"));
                namedButton("return-book-confirm").doClick();
                return true;
            });
            await(() -> visible(JTable.class).stream().anyMatch(table -> containsText(table, "Returned")
                    && containsText(table, "Smoke test book")), "Returned loan retained in All loans");
            onEdt(() -> {
                JTable table = visible(JTable.class).getFirst();
                JComboBox<?> view = visible(JComboBox.class).getFirst();
                String date = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Beirut"))
                        .format(java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy"));
                int row = table.getSelectedRow();
                if (row < 0 || !Integer.valueOf(returningLoanID).equals(table.getValueAt(row, 0))) {
                    throw new AssertionError("The returned loan should remain selected");
                }
                String returned = table.getValueAt(row, table.getColumnModel().getColumnIndex("Returned")).toString();
                if (!"All loans".equals(view.getSelectedItem()) || table.getRowCount() != 3
                        || !returned.startsWith(date) || !containsText(table, "4 / 5")) {
                    throw new AssertionError("The returned date and rating must remain on the loan row");
                }
                Object finalFee = table.getValueAt(row, table.getColumnModel().getColumnIndex("Late fee"));
                if (!"10,000 LBP".equals(finalFee)) throw new AssertionError("Expected the final one-day fee");
                view.setSelectedItem("History");
                if (!containsText(table, "4 / 5")) throw new AssertionError("Rating not shown in history");
                view.setSelectedItem("All loans");
                return true;
            });
            capture(data.resolve("returned-loan-row.png"));
            onEdt(() -> { button("Catalog").doClick(); return true; });
            await(() -> visible(JLabel.class).stream().anyMatch(label ->
                    ("book-rating-" + seededBook.getItemID()).equals(label.getName())
                            && "3.0 / 5 (2 ratings)".equals(label.getText())), "Catalog rating average refreshed");
            capture(data.resolve("rated-catalog.png"));
            onEdt(() -> { button("Dashboard").doClick(); return true; });
            assertDashboard(4, 4, 1, 0, 0);
            onEdt(() -> {
                button("Settings").doClick();
                button("Save").doClick();
                return true;
            });
            for (int attempt = 0; attempt < 100; attempt++) {
                Library savedReturn = XmlLibraryStorage.load(files.defaultLibraryPath());
                if (savedReturn.getActiveLoan(seededBook.getItemID()) == null) {
                    if (savedReturn.getLoanHistory().stream().noneMatch(loan -> loan.getItemID() == seededBook.getItemID()
                            && !loan.isActive() && loan.getRating() == 4)) {
                        throw new AssertionError("Rating did not survive saving and reopening");
                    }
                    onEdt(() -> { visible(JToggleButton.class).stream().filter(toggle -> "Dark appearance".equals(toggle.getAccessibleContext().getAccessibleName())).findFirst().orElseThrow().doClick(); return true; });
                    for (int themeAttempt = 0; themeAttempt < 100 && !files.isDarkMode(); themeAttempt++) Thread.sleep(100);
                    if (!files.isDarkMode()) throw new AssertionError("Theme change was not persisted");
                    await(() -> !mainFrame().getGlassPane().isVisible(), "Theme applied");
                    onEdt(() -> { button("Catalog").doClick(); return true; });
                    capture(data.resolve("catalog-dark.png"));
                    onEdt(() -> {
                        button("Settings").doClick();
                        button("Open sample library").doClick();
                        return true;
                    });
                    await(() -> !mainFrame().getGlassPane().isVisible(), "Sample library loaded");
                    onEdt(() -> {
                        button("Catalog").doClick();
                        if (cards("catalog-item-").size() != 10) {
                            throw new AssertionError("Sample catalog should display ten books");
                        }
                        return true;
                    });
                    await(() -> visible(JLabel.class).stream().anyMatch(label ->
                            label.getName() != null && label.getName().startsWith("cover-")
                            && label.getIcon() instanceof ImageIcon cover && cover.getIconHeight() >= 180),
                            "Larger sample cover artwork loaded");
                    capture(data.resolve("sample-catalog.png"));
                    onEdt(() -> { button("Dashboard").doClick(); return true; });
                    assertDashboard(10, 10, 10, 0, 0);
                    capture(data.resolve("dashboard-sample-dark.png"));
                    Library sample = XmlLibraryStorage.load(files.sampleLibraryPath());
                    List<LibraryItem> borrowed = sample.getItems().subList(0, 3);
                    LibraryItem fourth = sample.getItems().get(3);
                    Member borrower = sample.getMembers().getFirst();
                    onEdt(() -> {
                        button("Settings").doClick();
                        JSlider slider = visible(JSlider.class).stream()
                                .filter(field -> "loan-period-slider".equals(field.getName())).findFirst().orElseThrow();
                        slider.setValueIsAdjusting(true);
                        slider.setValue(2);
                        slider.setValueIsAdjusting(false);
                        if (button("Apply period") != null || visible(JLabel.class).stream()
                                .noneMatch(label -> "Current period: 10 days".equals(label.getText()))) {
                            throw new AssertionError("Slider did not apply the 10-day preset");
                        }
                        if (mainFrame().getIconImages().size() < 2 || visible(JLabel.class).stream()
                                .noneMatch(label -> "LIBRIX".equals(label.getText()) && label.getIcon() != null)) {
                            throw new AssertionError("Missing app or sidebar icon");
                        }
                        return true;
                    });
                    capture(data.resolve("settings-slider.png"));
                    openBorrowPicker();
                    onEdt(() -> {
                        JList<?> members = visible(JList.class).stream()
                                .filter(list -> "borrow-members".equals(list.getName())).findFirst().orElseThrow();
                        if (members.getModel().getSize() != 10) throw new AssertionError("Expected ten member names");
                        members.setSelectedIndex(0);
                        if (button("Borrow").isEnabled()) throw new AssertionError("Borrow requires an item selection");
                        for (LibraryItem item : borrowed) borrowItemControl(item.getItemID()).doClick();
                        if (borrowItemControl(fourth.getItemID()).isEnabled()) throw new AssertionError("Fourth item must be disabled");
                        if (!button("Borrow").isEnabled()) throw new AssertionError("Borrow selection was not enabled");
                        return true;
                    });
                    captureDialog(data.resolve("borrow-picker-dark.png"));
                    onEdt(() -> { button("Borrow").doClick(); return true; });
                    await(() -> visible(JTable.class).stream().anyMatch(table ->
                            borrowed.stream().allMatch(item -> containsText(table, item.getTitle()))
                                    && containsText(table, borrower.getName())),
                            "Selected book loaned to selected member");
                    onEdt(() -> { button("Dashboard").doClick(); return true; });
                    assertDashboard(10, 7, 10, 3, 0);
                    openBorrowPicker();
                    onEdt(() -> {
                        visible(JList.class).stream().filter(list -> "borrow-members".equals(list.getName()))
                                .findFirst().orElseThrow().setSelectedIndex(0);
                        if (borrowItemControl(fourth.getItemID()).isEnabled()) {
                            throw new AssertionError("Member already has three active loans");
                        }
                        button("Cancel").doClick();
                        button("Settings").doClick();
                        button("Save").doClick();
                        return true;
                    });
                    await(() -> !mainFrame().getGlassPane().isVisible(), "Batch saved");
                    Library saved = XmlLibraryStorage.load(files.sampleLibraryPath());
                    for (LibraryItem item : borrowed) {
                        Loan loan = saved.getActiveLoan(item.getItemID());
                        if (loan == null || loan.getMemberID() != borrower.getMemberID() || loan.getLoanPeriodDays() != 10) {
                            throw new AssertionError("Batch member or loan period mismatch");
                        }
                    }
                    System.out.println("PASS: Swing sign-in, minimum layout, search, rated return with late fee, save, dark theme, recommendations, sample catalog and borrow picker");
                    return;
                }
                Thread.sleep(100);
            }
            throw new AssertionError("Return was not saved");
        } finally {
            onEdt(() -> {
                for (Window window : Window.getWindows()) window.dispose();
                return true;
            });
        }
    }

    private static void openBorrowPicker() throws Exception {
        onEdt(() -> {
            button("Loans").doClick();
            SwingUtilities.invokeLater(() -> button("Borrow an item").doClick());
            return true;
        });
        await(() -> button("Borrow") != null, "Borrow an item dialog");
    }

    private static AbstractButton namedButton(String name) {
        return visible(AbstractButton.class).stream().filter(candidate -> name.equals(candidate.getName()))
                .findFirst().orElse(null);
    }

    private static AbstractButton borrowItemControl(int id) {
        return visible(AbstractButton.class).stream()
                .filter(candidate -> ("borrow-item-" + id).equals(candidate.getName()))
                .findFirst().orElse(null);
    }

    private static void captureDialog(Path target) throws Exception {
        onEdt(() -> {
            JDialog dialog = visible(JDialog.class).stream()
                    .filter(window -> "Borrow an item".equals(window.getTitle())).findFirst().orElseThrow();
            captureComponent(dialog.getRootPane(), target);
            return true;
        });
    }

    private static void assertDashboard(int items, int available, int members, int active, int overdue) throws Exception {
        await(() -> metric("items", items) && metric("available", available) && metric("members", members)
                && metric("active", active) && metric("overdue", overdue), "Dashboard figures");
    }

    private static boolean metric(String key, int expected) {
        return visible(JLabel.class).stream().anyMatch(label ->
                ("dashboard-" + key).equals(label.getName()) && Integer.toString(expected).equals(label.getText()));
    }

    private static JFrame mainFrame() {
        return java.util.Arrays.stream(Window.getWindows())
                .filter(window -> window.isShowing() && window instanceof JFrame).map(JFrame.class::cast)
                .findFirst().orElseThrow();
    }

    private static void capture(Path target) throws Exception {
        onEdt(() -> {
            JRootPane root = mainFrame().getRootPane();
            captureComponent(root, target);
            return true;
        });
    }

    private static void captureComponent(JRootPane root, Path target) {
        var snapshot = new java.awt.image.BufferedImage(root.getWidth(), root.getHeight(),
                java.awt.image.BufferedImage.TYPE_INT_RGB);
        var graphics = snapshot.createGraphics();
        try {
            root.printAll(graphics);
            javax.imageio.ImageIO.write(snapshot, "png", target.toFile());
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        } finally {
            graphics.dispose();
        }
    }

    private static boolean threeCatalogColumns() {
        List<JPanel> visible = cards("catalog-item-");
        if (visible.size() < 4 || visible.getFirst().getWidth() <= 0) return false;
        int firstRow = visible.getFirst().getY();
        return visible.stream().filter(card -> card.getY() == firstRow).count() == 3
                && visible.get(3).getY() > firstRow;
    }

    private static List<JPanel> cards(String prefix) {
        return visible(JPanel.class).stream()
                .filter(panel -> panel.getName() != null && panel.getName().startsWith(prefix)).toList();
    }

    private static boolean containsText(JTable table, String text) {
        for (int row = 0; row < table.getRowCount(); row++) {
            for (int col = 0; col < table.getColumnCount(); col++) {
                if (String.valueOf(table.getValueAt(row, col)).contains(text)) return true;
            }
        }
        return false;
    }

    private static AbstractButton button(String name) {
        return visible(AbstractButton.class).stream()
                .filter(b -> b.getText() != null && b.getText().strip().equalsIgnoreCase(name))
                .findFirst().orElse(null);
    }

    private static <T extends Component> List<T> visible(Class<T> type) {
        List<T> result = new ArrayList<>();
        for (Window window : Window.getWindows()) collect(window, type, result);
        return result;
    }

    private static <T extends Component> void collect(Component component, Class<T> type, List<T> result) {
        if (!component.isShowing()) return;
        if (type.isInstance(component)) result.add(type.cast(component));
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) collect(child, type, result);
        }
    }

    private static void await(Supplier<Boolean> condition, String label) throws Exception {
        for (int n = 0; n < 120; n++) {
            if (onEdt(condition)) return;
            Thread.sleep(100);
        }
        throw new AssertionError("Timed out waiting for " + label);
    }

    private static boolean onEdt(Supplier<Boolean> operation) throws Exception {
        boolean[] result = new boolean[1];
        SwingUtilities.invokeAndWait(() -> result[0] = operation.get());
        return result[0];
    }
}
