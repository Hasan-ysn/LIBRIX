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
        Library seed = new Library(10, 10);
        Book seededBook = new Book("Smoke test book", "Test author");
        Member seededMember = new Member("Demo", "Librarian");
        seed.addItem(seededBook);
        seed.addMember(seededMember);
        seed.setBookCategory(seededBook.getItemID(), "Engineering");
        seed.borrowItem(seededMember.getMemberID(), seededBook.getItemID());
        Book designBook = new Book("Designing Interfaces", "Jenifer Tidwell");
        seed.addItem(designBook);
        seed.setBookCategory(designBook.getItemID(), "Design");
        Book algorithms = new Book("Introduction to Algorithms", "Thomas H. Cormen");
        seed.addItem(algorithms);
        seed.setBookCategory(algorithms.getItemID(), "Computer Science");
        seed.addItem(new Magazine("IEEE Spectrum", "December 2026"));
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
            await(() -> cards("catalog-item-").stream().anyMatch(card -> "Smoke test book".equals(card.getAccessibleContext().getAccessibleName())), "Saved catalog cards loaded");
            capture(data.resolve("catalog-smoke.png"));
            onEdt(() -> {
                JFrame frame = mainFrame();
                frame.setSize(frame.getMinimumSize());
                frame.validate();
                return true;
            });
            capture(data.resolve("catalog-minimum.png"));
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
            for (String section : List.of("Catalog", "Members", "Loans", "Reports", "Settings")) {
                onEdt(() -> {
                    AbstractButton navigation = button(section);
                    if (navigation == null) throw new AssertionError(section + " navigation missing");
                    navigation.doClick();
                    return true;
                });
            }
            capture(data.resolve("settings-smoke.png"));
            onEdt(() -> {
                button("Loans").doClick();
                JTable loanTable = visible(JTable.class).get(0);
                if (!containsText(loanTable, "Smoke test book")) throw new AssertionError("Active loan missing");
                loanTable.setRowSelectionInterval(0, 0);
                SwingUtilities.invokeLater(() -> button("Return selected").doClick());
                return true;
            });
            await(() -> button("OK") != null || button("Yes") != null, "Return confirmation");
            onEdt(() -> {
                AbstractButton confirm = button("OK") != null ? button("OK") : button("Yes");
                confirm.doClick();
                return true;
            });
            await(() -> visible(JTable.class).stream().allMatch(table -> table.getRowCount() == 0), "Loan returned");
            onEdt(() -> {
                button("Settings").doClick();
                button("Save").doClick();
                return true;
            });
            for (int attempt = 0; attempt < 100; attempt++) {
                if (XmlLibraryStorage.load(files.defaultLibraryPath()).getActiveLoan(seededBook.getItemID()) == null) {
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
                            && label.getIcon() instanceof ImageIcon), "Sample cover artwork loaded");
                    capture(data.resolve("sample-catalog.png"));
                    System.out.println("PASS: Swing sign-in, minimum layout, search, return, save, dark theme and sample catalog");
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

    private static JFrame mainFrame() {
        return java.util.Arrays.stream(Window.getWindows())
                .filter(window -> window.isShowing() && window instanceof JFrame).map(JFrame.class::cast)
                .findFirst().orElseThrow();
    }

    private static void capture(Path target) throws Exception {
        onEdt(() -> {
            JRootPane root = mainFrame().getRootPane();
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
            return true;
        });
    }

    private static List<JPanel> cards(String prefix) {
        return visible(JPanel.class).stream().filter(panel -> panel.getName()!=null && panel.getName().startsWith(prefix)).toList();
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
