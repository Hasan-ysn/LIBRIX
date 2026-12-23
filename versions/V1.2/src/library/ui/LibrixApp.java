package library.ui;

import library.*;
import library.desktop.DesktopFiles;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.*;
import java.nio.file.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** Local librarian workspace. Domain rules remain in Library; disk work uses SwingWorker. */
public final class LibrixApp {
    private final JFrame frame = new JFrame("LIBRIX · Library workspace");
    private final DesktopFiles files;
    private Library library = new Library(2000, 2000);
    private Path libraryPath;
    private boolean dirty, busy, dark, authenticated;
    private String currentPage = "Catalog";
    private final java.util.Map<String, JButton> navigation = new java.util.LinkedHashMap<>();
    private final JPanel root = new JPanel(new BorderLayout());
    private final JPanel pages = new JPanel(new CardLayout());
    private final JLabel fileStatus = new JLabel();
    private final JLabel notice = new JLabel("Welcome to your library workspace.");
    private final DefaultTableModel catalogModel = model("ID", "Title", "Type", "Author / issue", "Category", "Status");
    private final DefaultTableModel loansModel = model("Loan", "Item", "Borrower", "Borrowed", "Due", "Returned", "Status");
    private final JTable loans = table(loansModel);
    private final JTextField catalogSearch = new PremiumStyle.RoundedSearch(24, "Search titles, authors, categories, or IDs"), memberSearch = new PremiumStyle.RoundedSearch(24, "Search members by name or ID");
    private final CardGrid catalogGrid = new CardGrid(192, 282), membersGrid = new CardGrid(260, 174);
    private final JPanel inlineItem = new PremiumStyle.Card(), inlineMember = new PremiumStyle.Card();
    private int selectedCatalogID = -1, selectedMemberID = -1;
    private long cardGeneration;
    private Path coverDataset;
    private final java.util.Map<Integer, JLabel> thumbnails = new java.util.LinkedHashMap<>();
    private final java.util.Map<Integer, ImageIcon> thumbnailCache = new java.util.LinkedHashMap<>();
    private final java.util.Set<Integer> pendingCovers = new java.util.HashSet<>();
    private final JComboBox<String> loanView = new JComboBox<>(new String[]{"Active", "Overdue", "History"});
    private final JLabel cover = new JLabel("No cover", SwingConstants.CENTER);
    private final JTextArea itemDetails = new JTextArea(8, 19), memberDetails = new JTextArea(8, 24);
    private final JSpinner period = new JSpinner(new SpinnerNumberModel(7, 1, 3650, 1));
    private final PremiumStyle.ThemeSwitch darkToggle = new PremiumStyle.ThemeSwitch();
    private final JLabel currentLibrary = new JLabel();
    private final JLabel catalogSummary = new JLabel();
    private long coverRequest;

    public LibrixApp(Path dataDirectory) {
        files = new DesktopFiles(dataDirectory);
        libraryPath = files.defaultLibraryPath();
    }

    public static void main(String[] args) {
        Path dataDirectory = args.length == 0 ? Path.of("data") : Path.of(args[0]);
        SwingUtilities.invokeLater(() -> new LibrixApp(dataDirectory).start());
    }

    private void start() {
        frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent event) {
                if (!busy) confirmUnsaved(frame::dispose);
            }
        });
        frame.setMinimumSize(new Dimension(960, 650));
        frame.setSize(1220, 800);
        frame.setLocationRelativeTo(null);
        frame.setContentPane(root);
        JPanel blocker = new JPanel();
        blocker.setOpaque(false);
        blocker.addMouseListener(new MouseAdapter() { });
        blocker.addKeyListener(new KeyAdapter() { });
        frame.setGlassPane(blocker);
        frame.setVisible(true);
        work(() -> {
            boolean account = files.hasAccount();
            try { return new boolean[]{account, files.isDarkMode(), false}; }
            catch (java.io.IOException ex) { return new boolean[]{account, false, true}; }
        }, state -> {
            dark = state[1];
            showSignIn(!state[0]);
            if (state[2]) error("The saved appearance could not be read. Light appearance is being used; choose your preference in Settings.");
        });
    }

    private void showSignIn(boolean create) {
        root.removeAll();
        JPanel card = column();
        card.setBorder(new EmptyBorder(24, 12, 24, 12));
        card.setPreferredSize(new Dimension(380, 430));
        card.add(title(create ? "Make it your own." : "Welcome back.", 31));
        card.add(Box.createVerticalStrut(9));
        card.add(new JLabel(create ? "Create your local librarian account." : "Sign in to continue to your workspace."));
        JTextField username = new JTextField(24);
        JPasswordField password = new JPasswordField(24);
        JLabel feedback = new JLabel(" ");
        username.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44)); username.setPreferredSize(new Dimension(350, 44));
        password.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44)); password.setPreferredSize(new Dimension(350, 44));
        card.add(Box.createVerticalStrut(32));
        card.add(new JLabel("Username")); card.add(username);
        card.add(Box.createVerticalStrut(12));
        card.add(new JLabel("Password")); card.add(password);
        card.add(new JLabel(create ? "Use at least 8 characters." : "Credentials stay on this computer."));
        card.add(Box.createVerticalStrut(25));
        JButton enter = button(create ? "Create account" : "Sign in", () -> {
            char[] secret = password.getPassword();
            String user = username.getText().trim();
            if (user.isBlank() || (create && secret.length < 8) || secret.length == 0) {
                Arrays.fill(secret, '\0');
                feedback.setText("Enter a username and " + (create ? "a password of at least 8 characters." : "password."));
                return;
            }
            password.setText("");
            work(() -> {
                try {
                    if (create) { files.createAccount(user, secret); return true; }
                    return files.authenticate(user, secret);
                } finally { Arrays.fill(secret, '\0'); }
            }, accepted -> {
                if (!accepted) { feedback.setText("Username or password is incorrect."); return; }
                authenticated = true;
                buildWorkspace();
                work(files::openDefaultLibrary, loaded -> {
                    replaceLibrary(loaded); dirty = false;
                    refresh();
                });
            });
        });
        ((PremiumStyle.ActionButton)enter).variant("primary");
        enter.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46)); enter.setPreferredSize(new Dimension(350, 46));
        card.add(enter); card.add(Box.createVerticalStrut(12)); card.add(feedback);
        for (Component child : card.getComponents()) if (child instanceof JComponent jc) jc.setAlignmentX(Component.LEFT_ALIGNMENT);
        JPanel centered = new JPanel(new GridBagLayout()); centered.add(card);
        JPanel split = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints(); gbc.gridx=0; gbc.gridy=0; gbc.weightx=.46; gbc.weighty=1; gbc.fill=GridBagConstraints.BOTH;
        split.add(new PremiumStyle.BrandPanel(), gbc);
        gbc.gridx=1; gbc.weightx=.54; split.add(centered, gbc);
        root.add(split);
        applyTheme();
        frame.getRootPane().setDefaultButton(enter);
        SwingUtilities.invokeLater(username::requestFocusInWindow);
    }

    private void buildWorkspace() {
        root.removeAll();
        JPanel sidebar = column();
        sidebar.putClientProperty("sidebar", true);
        sidebar.setBorder(new EmptyBorder(32, 18, 24, 18));
        sidebar.setPreferredSize(new Dimension(205, 0));
        sidebar.add(title("LIBRIX", 27));
        JLabel role = new JLabel("LIBRARY WORKSPACE"); role.setFont(new Font("Segoe UI", Font.PLAIN, 9)); sidebar.add(role);
        sidebar.add(Box.createVerticalStrut(46));
        for (String name : new String[]{"Catalog", "Members", "Loans", "Reports", "Settings"}) {
            JButton nav = button(name, () -> showPage(name));
            navigation.put(name, nav);
            ((PremiumStyle.ActionButton)nav).variant("nav");
            nav.setIcon(PremiumStyle.icon(name)); nav.setIconTextGap(13); nav.setHorizontalAlignment(SwingConstants.LEFT);
            nav.setAlignmentX(Component.LEFT_ALIGNMENT);
            nav.setMaximumSize(new Dimension(169, 46));
            sidebar.add(nav); sidebar.add(Box.createVerticalStrut(9));
        }
        sidebar.add(Box.createVerticalGlue());
        JLabel local = new JLabel("LOCAL LIBRARIAN"); local.setFont(new Font("Segoe UI", Font.BOLD, 10)); sidebar.add(local);
        sidebar.add(Box.createVerticalStrut(8));
        sidebar.add(new JLabel("LIBRIX / V1.2"));
        pages.removeAll();
        pages.add(catalogPage(), "Catalog"); pages.add(membersPage(), "Members");
        pages.add(loansPage(), "Loans"); pages.add(reportsPage(), "Reports"); pages.add(settingsPage(), "Settings");
        JPanel workspace = new JPanel(new BorderLayout(0, 12));
        workspace.setBorder(new EmptyBorder(25, 28, 18, 28));
        fileStatus.setBorder(new EmptyBorder(0, 0, 8, 0));
        workspace.add(fileStatus, BorderLayout.NORTH); workspace.add(pages);
        notice.setBorder(new EmptyBorder(10, 0, 0, 0)); workspace.add(notice, BorderLayout.SOUTH);
        root.add(sidebar, BorderLayout.WEST); root.add(workspace);
        frame.getRootPane().setDefaultButton(null);
        frame.getRootPane().registerKeyboardAction(e -> save(false, () -> { }),
                KeyStroke.getKeyStroke(KeyEvent.VK_S, InputEvent.CTRL_DOWN_MASK), JComponent.WHEN_IN_FOCUSED_WINDOW);
        refresh(); showPage("Catalog"); applyTheme();
    }

    private JPanel catalogPage() {
        JPanel page = page("Library catalog", "Explore your collection. Select a cover to see details and actions.");
        JButton add = button("Add item", () -> { });
        ((PremiumStyle.ActionButton)add).variant("primary");
        JPopupMenu menu = new JPopupMenu();
        JMenuItem book = new JMenuItem("Add book"), magazine = new JMenuItem("Add magazine");
        book.addActionListener(e -> editItem(null,true)); magazine.addActionListener(e -> editItem(null,false));
        menu.add(book);menu.add(magazine);add.addActionListener(e -> { if (!busy) menu.show(add,0,add.getHeight()); });
        JPanel toolbar = new JPanel(new BorderLayout(16,12)); toolbar.add(catalogSearch);toolbar.add(add,BorderLayout.EAST);
        JPanel heading = new JPanel(new BorderLayout(0,14)); heading.add(toolbar);heading.add(catalogSummary,BorderLayout.SOUTH);
        JPanel content = new JPanel(new BorderLayout(0,16));content.add(heading,BorderLayout.NORTH);
        JPanel display = new PremiumStyle.Card();display.setLayout(new BorderLayout(0,12));display.setBorder(new EmptyBorder(14,14,14,14));
        inlineItem.setLayout(new BorderLayout(18,10));inlineItem.setVisible(false);display.add(inlineItem,BorderLayout.NORTH);
        JScrollPane scroll = cardScroll(catalogGrid);scroll.getViewport().addChangeListener(e -> loadVisibleThumbnails());
        display.add(scroll);content.add(display);page.add(content);
        watch(catalogSearch,this::refreshCatalog);
        return page;
    }

    private JPanel membersPage() {
        JPanel page = page("Members", "Your library community, with current loans a click away.");
        JButton add=button("Add member",()->editMember(null));((PremiumStyle.ActionButton)add).variant("primary");
        JPanel toolbar=new JPanel(new BorderLayout(16,12));toolbar.add(memberSearch);toolbar.add(add,BorderLayout.EAST);
        JPanel content=new JPanel(new BorderLayout(0,18));content.add(toolbar,BorderLayout.NORTH);
        JPanel display=new PremiumStyle.Card();display.setLayout(new BorderLayout(0,14));display.setBorder(new EmptyBorder(14,14,14,14));
        inlineMember.setLayout(new BorderLayout(15,8));inlineMember.setVisible(false);display.add(inlineMember,BorderLayout.NORTH);
        display.add(cardScroll(membersGrid));content.add(display);page.add(content);
        watch(memberSearch,this::refreshMembers);
        return page;
    }

    private static JScrollPane cardScroll(CardGrid grid) {
        JScrollPane scroll=new JScrollPane(grid,ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.putClientProperty("borderless",true);scroll.setBorder(null);scroll.getVerticalScrollBar().setUnitIncrement(26);return scroll;
    }

    /** Adaptive card columns keep the collection accessible through vertical scrolling. */
    private static final class CardGrid extends JPanel implements Scrollable {
        private static final long serialVersionUID=1L;
        private final int minimumWidth,cardHeight;
        CardGrid(int minimumWidth,int cardHeight) { this.minimumWidth=minimumWidth;this.cardHeight=cardHeight;setLayout(null);setOpaque(false); }
        private int columns() { int width=getParent() instanceof JViewport v?v.getWidth():getWidth();return Math.max(1,(width+16)/(minimumWidth+16)); }
        @Override public Dimension getPreferredSize() {int columns=columns(),rows=(getComponentCount()+columns-1)/columns;return new Dimension(minimumWidth,Math.max(100,rows*(cardHeight+16)));}
        @Override public void doLayout() {int columns=columns(),width=Math.max(1,(getWidth()-(columns-1)*16)/columns);for(int i=0;i<getComponentCount();i++)getComponent(i).setBounds((i%columns)*(width+16),(i/columns)*(cardHeight+16),width,cardHeight);}
        public Dimension getPreferredScrollableViewportSize(){return new Dimension(600,450);}
        public int getScrollableUnitIncrement(Rectangle r,int orientation,int direction){return 26;}
        public int getScrollableBlockIncrement(Rectangle r,int orientation,int direction){return Math.max(26,r.height-40);}
        public boolean getScrollableTracksViewportWidth(){return true;}
        public boolean getScrollableTracksViewportHeight(){return false;}
    }

    private JPanel loansPage() {
        JPanel page = page("Loans", "Borrow, return, and review the complete lending history.");
        JPanel body = new JPanel(new BorderLayout(0, 12));
        body.add(flow(new JLabel("View"), loanView, button("Borrow an item", this::borrow),
                button("Return selected", this::returnSelected)), BorderLayout.NORTH);
        body.add(new JScrollPane(loans)); page.add(body);
        loanView.addActionListener(e -> refreshLoans());
        return page;
    }

    private JPanel reportsPage() {
        JPanel page = page("Reports", "Export UTF-8 CSV files for spreadsheets and your records.");
        JPanel body = column();
        body.add(new JLabel("Catalog exports follow your current Catalog search and filters."));
        body.add(Box.createVerticalStrut(18));
        body.add(button("Export displayed catalog", () -> export(catalogModel, "catalog.csv")));
        body.add(Box.createVerticalStrut(18));
        body.add(new JLabel("Loan exports follow the selected Active, Overdue, or History view."));
        body.add(Box.createVerticalStrut(12));
        body.add(button("Export current loan view", () -> export(loansModel, "loans.csv")));
        body.add(Box.createVerticalGlue()); page.add(body);
        return page;
    }

    private JPanel settingsPage() {
        JPanel page = page("Settings", "Manage appearance, lending defaults, and library files.");
        JPanel sections = column();
        sections.setOpaque(false);
        darkToggle.addActionListener(e -> {
            boolean selected = darkToggle.isSelected();
            if (busy) {
                darkToggle.setSelected(dark);
                return;
            }
            work(() -> { files.setDarkMode(selected); return selected; }, value -> {
                dark = value;
                applyTheme();
                darkToggle.requestFocusInWindow();
            });
        });
        sections.add(settingsCard("Appearance", "Choose light or dark mode.", darkToggle));
        sections.add(Box.createVerticalStrut(10));

        JPanel lending = flow(new JLabel("Days"), period, button("Apply period", () -> {
            try {
                period.commitEdit();
                library.setLoanPeriodDays(((Number) period.getValue()).intValue());
                changed("Borrowing period updated.");
            } catch (Exception ex) {
                error("Enter a whole number between 1 and 3650.");
            }
        }));
        lending.setOpaque(false);
        sections.add(settingsCard("Borrowing period", "Applies to future loans. Enter 1 to 3650 days.", lending));
        sections.add(Box.createVerticalStrut(10));

        JPanel fileActions = flow(button("Open library…", this::openLibrary),
                button("Save", () -> save(false, () -> { })),
                button("Save as…", () -> save(true, () -> { })),
                button("Load backup", this::loadBackup));
        fileActions.setOpaque(false);
        PremiumStyle.Card fileCard = settingsCard("Library file", "Save keeps a backup of the previous valid file.", null);
        JPanel fileContent = new JPanel(new BorderLayout(0, 4));
        fileContent.setOpaque(false);
        currentLibrary.setFont(new Font("Segoe UI", Font.BOLD, 13));
        fileContent.add(currentLibrary, BorderLayout.NORTH);
        fileContent.add(fileActions, BorderLayout.CENTER);
        fileCard.add(fileContent, BorderLayout.SOUTH);
        sections.add(fileCard);
        sections.add(Box.createVerticalStrut(10));
        sections.add(settingsCard("Sample library", "Open a separate collection of example books and members.",
                button("Open sample library", this::openSampleLibrary)));

        JPanel scrollContent = new JPanel(new BorderLayout());
        scrollContent.add(sections, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(scrollContent,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.putClientProperty("borderless", true);
        scroll.getVerticalScrollBar().setUnitIncrement(20);
        page.add(scroll, BorderLayout.CENTER);
        return page;
    }

    private static PremiumStyle.Card settingsCard(String name, String description, JComponent control) {
        PremiumStyle.Card card = new PremiumStyle.Card();
        card.setLayout(new BorderLayout(18, 8));
        card.setBorder(new EmptyBorder(12, 18, 12, 18));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        JPanel heading = column();
        heading.setOpaque(false);
        heading.add(title(name, 17));
        heading.add(Box.createVerticalStrut(5));
        JLabel caption = new JLabel(description);
        caption.putClientProperty("muted", true);
        heading.add(caption);
        card.add(heading, BorderLayout.CENTER);
        if (control != null) {
            JPanel alignment = new JPanel(new GridBagLayout());
            alignment.setOpaque(false);
            alignment.add(control);
            card.add(alignment, BorderLayout.EAST);
        }
        return card;
    }

    private void refresh() {
        refreshCatalog(); refreshMembers(); refreshLoans();
        period.setValue(library.getLoanPeriodDays()); darkToggle.setSelected(dark);
        fileStatus.setText((dirty ? "● Unsaved changes   ·   " : "Saved   ·   ") + libraryPath.getFileName());
        fileStatus.setToolTipText(libraryPath.toAbsolutePath().toString());
        currentLibrary.setText("Active file  ·  " + libraryPath.getFileName());
        currentLibrary.setToolTipText(libraryPath.toAbsolutePath().toString());
        frame.setTitle("LIBRIX V1.2" + (dirty ? " *" : "") + " · " + currentPage);
    }

    private void refreshCatalog() {
        if (coverDataset==null || !samePath(coverDataset,libraryPath)) { coverDataset=libraryPath;thumbnailCache.clear(); }
        cardGeneration++;pendingCovers.clear();thumbnails.clear();catalogGrid.removeAll();catalogModel.setRowCount(0);
        List<LibraryItem> all=library.getItems();long available=all.stream().filter(LibraryItem::isAvailable).count();
        String query=catalogSearch.getText().trim().toLowerCase(Locale.ROOT);
        for (LibraryItem item:all) {
            String type=item instanceof Book?"Book":item instanceof Magazine?"Magazine":"Item";
            String extra=item instanceof Book b?b.getAuthor():item instanceof Magazine m?m.getIssueDate():"";
            String category=item instanceof Book b?b.getCategory():"";
            if (!(item.getItemID()+" "+item.getTitle()+" "+extra+" "+category+" "+type).toLowerCase(Locale.ROOT).contains(query))continue;
            catalogModel.addRow(new Object[]{item.getItemID(),item.getTitle(),type,extra,category,item.isAvailable()?"Available":"Borrowed"});
            catalogGrid.add(itemCard(item,extra,type));
        }
        catalogSummary.setText(catalogModel.getRowCount()+" items shown  /  "+available+" available in collection");
        if(catalogModel.getRowCount()==0)catalogGrid.add(emptyCard("No matching items",query.isEmpty()?"Add a book or magazine to begin.":"Try another title, author, category, or ID."));
        if (!thumbnails.containsKey(selectedCatalogID)) selectedCatalogID = -1;
        showItemDetails();catalogGrid.revalidate();catalogGrid.repaint();SwingUtilities.invokeLater(this::loadVisibleThumbnails);
    }

    private JPanel itemCard(LibraryItem item,String extra,String type) {
        JPanel card=new PremiumStyle.Card();card.setBorder(new EmptyBorder(12,12,12,12));card.setLayout(new BorderLayout(0,8));
        card.setName("catalog-item-"+item.getItemID());card.getAccessibleContext().setAccessibleName(item.getTitle());
        JLabel thumb=new JLabel(PremiumStyle.placeholderCover(),SwingConstants.CENTER);thumb.setName("cover-"+item.getItemID());
        thumb.setPreferredSize(new Dimension(128,154));thumb.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        thumb.addMouseListener(new MouseAdapter(){@Override public void mouseClicked(MouseEvent e){selectItem(item.getItemID());}});
        thumbnails.put(item.getItemID(),thumb);if(thumbnailCache.containsKey(item.getItemID()))setThumbnail(thumb,thumbnailCache.get(item.getItemID()));card.add(thumb,BorderLayout.NORTH);
        JPanel text=column();text.setOpaque(false);JLabel title=title(item.getTitle(),14);title.setToolTipText(item.getTitle());text.add(title);
        JLabel subtitle=new JLabel(extra);subtitle.setToolTipText(extra);subtitle.putClientProperty("muted",true);text.add(subtitle);
        JLabel status=new JLabel(type+"  /  "+(item.isAvailable()?"Available":"Borrowed"));status.putClientProperty("muted",true);text.add(status);card.add(text);
        JButton details=button("View details",()->selectItem(item.getItemID()));details.setName("select-item-"+item.getItemID());details.getAccessibleContext().setAccessibleName("View details for "+item.getTitle());card.add(details,BorderLayout.SOUTH);
        themeTree(card,PremiumStyle.background(),PremiumStyle.text(),PremiumStyle.surface(),PremiumStyle.soft());return card;
    }

    private void selectItem(int id) { selectedCatalogID=id;showItemDetails();inlineItem.getParent().revalidate(); }

    private void loadVisibleThumbnails() {
        if (!"Catalog".equals(currentPage) || !catalogGrid.isShowing())return;
        Rectangle visible=catalogGrid.getVisibleRect();List<Integer> ids=new ArrayList<>();
        for(var entry:thumbnails.entrySet()) {Component card=entry.getValue().getParent();if(card.getBounds().intersects(visible)&&!thumbnailCache.containsKey(entry.getKey())&&pendingCovers.add(entry.getKey()))ids.add(entry.getKey());}
        if(ids.isEmpty())return;long generation=cardGeneration;Path dataset=libraryPath;
        new SwingWorker<java.util.Map<Integer,ImageIcon>,Void>() {
            protected java.util.Map<Integer,ImageIcon> doInBackground(){java.util.Map<Integer,ImageIcon> images=new java.util.HashMap<>();for(int id:ids)try{images.put(id,files.loadCover(dataset,id,128,150));}catch(Exception ex){images.put(id,null);}return images;}
            protected void done(){if(generation!=cardGeneration)return;try{for(var entry:get().entrySet()){thumbnailCache.put(entry.getKey(),entry.getValue());JLabel label=thumbnails.get(entry.getKey());if(label!=null)setThumbnail(label,entry.getValue());}}catch(Exception ignored){/* Keep the placeholder when cover art cannot be read. */}pendingCovers.removeAll(ids);}
        }.execute();
    }
    private static void setThumbnail(JLabel label,ImageIcon icon){label.setIcon(icon==null?PremiumStyle.placeholderCover():icon);}
    private static JPanel emptyCard(String heading,String explanation){JPanel card=new PremiumStyle.Card();card.setLayout(new BorderLayout(0,12));card.add(title(heading,16),BorderLayout.NORTH);card.add(new JLabel("<html>"+explanation+"</html>"));return card;}

    private void refreshMembers() {
        membersGrid.removeAll();String query=memberSearch.getText().trim().toLowerCase(Locale.ROOT);
        java.util.Map<Integer,Integer> counts=new java.util.HashMap<>();for(Loan loan:library.getLoanHistory())if(loan.isActive())counts.merge(loan.getMemberID(),1,Integer::sum);
        for(Member member:library.getMembers()) {
            if(!(member.getMemberID()+" "+member.getName()).toLowerCase(Locale.ROOT).contains(query))continue;
            int count=counts.getOrDefault(member.getMemberID(),0);
            JPanel card=new PremiumStyle.Card();card.setLayout(new BorderLayout(0,14));card.setName("member-card-"+member.getMemberID());card.getAccessibleContext().setAccessibleName(member.getName());
            JPanel names=column();names.setOpaque(false);names.add(title(member.getName(),17));names.add(Box.createVerticalStrut(8));names.add(new JLabel("Member #"+member.getMemberID()+"  /  "+count+" active loans"));card.add(names,BorderLayout.NORTH);
            JPanel actions=new JPanel(new GridLayout(2,1,0,7));actions.setOpaque(false);
            JButton loans=button("View loans",()->{selectedMemberID=member.getMemberID();showMemberDetails();inlineMember.getParent().revalidate();});loans.setName("member-loans-"+member.getMemberID());actions.add(loans);
            JPanel editActions=new JPanel(new GridLayout(1,2,8,0));editActions.setOpaque(false);editActions.add(button("Edit",()->editMember(member)));editActions.add(button("Delete",()->{selectedMemberID=member.getMemberID();deleteMember();}));actions.add(editActions);card.add(actions,BorderLayout.SOUTH);
            themeTree(card,PremiumStyle.background(),PremiumStyle.text(),PremiumStyle.surface(),PremiumStyle.soft());membersGrid.add(card);
        }
        if(membersGrid.getComponentCount()==0)membersGrid.add(emptyCard("No matching members","Register a member or try another name or ID."));
        String selectedCard = "member-card-" + selectedMemberID;
        if (java.util.Arrays.stream(membersGrid.getComponents()).noneMatch(card -> selectedCard.equals(card.getName()))) selectedMemberID = -1;
        showMemberDetails();membersGrid.revalidate();membersGrid.repaint();
    }

    private List<Loan> displayedLoans() {
        if (loanView.getSelectedIndex() == 1) return library.getOverdueLoans();
        return library.getLoanHistory().stream().filter(l -> loanView.getSelectedIndex() == 0 ? l.isActive() : !l.isActive()).toList();
    }

    private void refreshLoans() {
        loansModel.setRowCount(0);
        List<Integer> overdue = library.getOverdueLoans().stream().map(Loan::getLoanID).toList();
        for (Loan l : displayedLoans()) loansModel.addRow(new Object[]{l.getLoanID(), l.getItemTitleSnapshot() + " (#" + l.getItemID() + ")",
                l.getMemberNameSnapshot() + " (#" + l.getMemberID() + ")", date(l.getBorrowedAt()),
                l.hasDeadline() ? l.getDueDate() : "Unknown (legacy loan)", date(l.getReturnedAt()),
                !l.isActive() ? "Returned" : overdue.contains(l.getLoanID()) ? "Overdue" : "Active"});
    }

    private LibraryItem selectedItem() { return library.searchItemByID(selectedCatalogID); }
    private Member selectedMember() { return library.findMemberByID(selectedMemberID); }
    private static int selectedID(JTable table) {
        int row = table.getSelectedRow();
        return row < 0 ? -1 : ((Number)table.getValueAt(row, 0)).intValue();
    }

    private void showItemDetails() {
        LibraryItem item=selectedItem();inlineItem.removeAll();inlineItem.setVisible(item!=null);if(item==null)return;
        JPanel text=column();text.setOpaque(false);text.add(title(item.getTitle(),19));text.add(Box.createVerticalStrut(7));
        String extra=item instanceof Book b?b.getAuthor():item instanceof Magazine m?m.getIssueDate():"";
        text.add(new JLabel(extra+"  /  Item #"+item.getItemID()+"  /  "+(item.isAvailable()?"Available":"Borrowed")));
        if(item instanceof Book b&&!b.getCategory().isBlank())text.add(new JLabel(b.getCategory()));inlineItem.add(text,BorderLayout.NORTH);
        JPanel actions=new JPanel(new GridLayout(0,3,8,8));actions.add(button("Edit selected",()->editItem(item,item instanceof Book)));actions.add(button("Delete selected",this::deleteItem));actions.setOpaque(false);
        if(item instanceof Book){actions.add(button("Choose book cover",this::importCover));actions.add(button("Remove cover",this::removeCover));}
        actions.add(button("Close details",()->{selectedCatalogID=-1;showItemDetails();inlineItem.getParent().revalidate();}));
        inlineItem.add(actions);
        themeTree(inlineItem,PremiumStyle.background(),PremiumStyle.text(),PremiumStyle.surface(),PremiumStyle.soft());inlineItem.revalidate();inlineItem.repaint();
    }

    private void showMemberDetails() {
        Member member=selectedMember();inlineMember.removeAll();inlineMember.setVisible(member!=null);if(member==null)return;
        JPanel text=column();text.setOpaque(false);text.add(title(member.getName()+" - current loans",18));int count=0;
        for(Loan loan:library.getLoanHistory())if(loan.isActive()&&loan.getMemberID()==member.getMemberID()){text.add(new JLabel(loan.getItemTitleSnapshot()+" / Due: "+(loan.hasDeadline()?loan.getDueDate():"Unknown")));count++;}
        if(count==0)text.add(new JLabel("No active loans."));
        JScrollPane scroll=new JScrollPane(text);scroll.putClientProperty("borderless",true);scroll.setPreferredSize(new Dimension(400,66));inlineMember.add(scroll);
        JPanel close = new JPanel(new GridBagLayout());
        close.setOpaque(false);
        close.add(button("Close loans",()->{selectedMemberID=-1;showMemberDetails();inlineMember.getParent().revalidate();}));
        inlineMember.add(close, BorderLayout.EAST);
        themeTree(inlineMember,PremiumStyle.background(),PremiumStyle.text(),PremiumStyle.surface(),PremiumStyle.soft());inlineMember.revalidate();inlineMember.repaint();
    }

    private void editItem(LibraryItem item, boolean book) {
        JTextField title = new JTextField(item == null ? "" : item.getTitle(), 26);
        JTextField extra = new JTextField(item instanceof Book b ? b.getAuthor() : item instanceof Magazine m ? m.getIssueDate() : "", 26);
        JTextField category = new JTextField(item instanceof Book b ? b.getCategory() : "", 26);
        JPanel form = column(); labeled(form, "Title", title); labeled(form, book ? "Author" : "Issue date", extra);
        if (book) labeled(form, "Category (optional)", category);
        while (JOptionPane.showConfirmDialog(frame, form, (item == null ? "Add " : "Edit ") + (book ? "book" : "magazine"),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            if (!validRequired(title.getText(), extra.getText()) || !validText(category.getText())) {
                error("Title and author / issue date are required. Remove unsupported control characters."); continue;
            }
            boolean ok;
            if (item == null) {
                LibraryItem created = book ? new Book(title.getText().trim(), extra.getText().trim()) : new Magazine(title.getText().trim(), extra.getText().trim());
                ok = library.tryAddItem(created);
                if (ok && book) ok = library.setBookCategory(created.getItemID(), category.getText().trim());
            } else {
                ok = book ? library.editBook(item.getItemID(), title.getText().trim(), extra.getText().trim())
                        : library.editMagazine(item.getItemID(), title.getText().trim(), extra.getText().trim());
                if (ok && book) ok = library.setBookCategory(item.getItemID(), category.getText().trim());
            }
            if (ok) { changed("Catalog updated."); return; }
            error("Unable to update the item. Check the library capacity and the entered text.");
        }
    }

    private void editMember(Member member) {
        JTextField first = new JTextField(member == null ? "" : member.getFirstName(), 26);
        JTextField last = new JTextField(member == null ? "" : member.getLastName(), 26);
        JPanel form = column(); labeled(form, "First name", first); labeled(form, "Last name", last);
        while (JOptionPane.showConfirmDialog(frame, form, member == null ? "Add member" : "Edit member", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            if (!validRequired(first.getText(), last.getText())) { error("Both names are required. Remove unsupported control characters."); continue; }
            boolean ok = member == null ? library.tryAddMember(new Member(first.getText().trim(), last.getText().trim()))
                    : library.editMember(member.getMemberID(), first.getText().trim(), last.getText().trim());
            if (ok) { changed("Member details updated."); return; }
            error("Unable to update the member. Check capacity and entered names.");
        }
    }

    private void deleteItem() {
        LibraryItem item = selectedItem(); if (item == null) { error("Select an item first."); return; }
        if (!confirm("Delete “" + item.getTitle() + "” (#" + item.getItemID() + ")?")) return;
        if (library.deleteItem(item.getItemID())) changed("Item deleted. Loan history is preserved.");
        else error("This item has an active loan. Return it before deleting it.");
    }

    private void deleteMember() {
        Member member = selectedMember(); if (member == null) { error("Select a member first."); return; }
        if (!confirm("Delete “" + member.getName() + "” (#" + member.getMemberID() + ")?")) return;
        if (library.deleteMember(member.getMemberID())) changed("Member deleted. Loan history is preserved.");
        else error("This member has an active loan. Return all items before deleting the member.");
    }

    private record Choice(int id, String label) { @Override public String toString() { return label + " (#" + id + ")"; } }

    private void borrow() {
        JComboBox<Choice> member = new JComboBox<>(), item = new JComboBox<>();
        for (Member m : library.getMembers()) member.addItem(new Choice(m.getMemberID(), m.getName()));
        for (LibraryItem i : library.getItems()) if (i.isAvailable()) item.addItem(new Choice(i.getItemID(), i.getTitle()));
        if (member.getItemCount() == 0 || item.getItemCount() == 0) { error("Add a member and an available item before borrowing."); return; }
        JPanel form = column(); labeled(form, "Member", member); labeled(form, "Available item", item);
        form.add(new JLabel("New loans use a " + library.getLoanPeriodDays() + " day borrowing period."));
        if (JOptionPane.showConfirmDialog(frame, form, "Borrow an item", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        if (library.tryBorrowItem(((Choice)member.getSelectedItem()).id(), ((Choice)item.getSelectedItem()).id())) changed("Item borrowed successfully.");
        else error("Borrowing was rejected. Check member, item availability, and the system clock.");
    }

    private void returnSelected() {
        int id = selectedID(loans);
        Loan selected = library.getLoanHistory().stream().filter(l -> l.getLoanID() == id).findFirst().orElse(null);
        if (selected == null || !selected.isActive()) { error("Select an active loan to return."); return; }
        if (confirm("Return “" + selected.getItemTitleSnapshot() + "” borrowed by " + selected.getMemberNameSnapshot() + "?")) {
            if (library.tryReturnItem(selected.getMemberID(), selected.getItemID())) changed("Item returned successfully.");
            else error("The return was rejected. The loan remains unchanged.");
        }
    }

    private void importCover() {
        LibraryItem item = selectedItem();
        if (!(item instanceof Book)) { error("Select a book first."); return; }
        JFileChooser chooser = new JFileChooser(); chooser.setDialogTitle("Choose a book cover image");
        if (chooser.showOpenDialog(frame) != JFileChooser.APPROVE_OPTION) return;
        Path image = chooser.getSelectedFile().toPath(), target = libraryPath; int id = item.getItemID();
        work(() -> { files.importCover(target, id, image); return true; }, ok -> { thumbnailCache.remove(id); refreshCatalog(); notice.setText("Book cover saved locally."); });
    }

    private void removeCover() {
        LibraryItem item = selectedItem(); if (!(item instanceof Book)) { error("Select a book first."); return; }
        if (!confirm("Remove the cover for “" + item.getTitle() + "”?")) return;
        Path target = libraryPath; int id = item.getItemID();
        work(() -> { files.removeCover(target, id); return true; }, ok -> { thumbnailCache.remove(id); refreshCatalog(); notice.setText("Book cover removed."); });
    }

    private void export(DefaultTableModel source, String filename) {
        List<String> headings = new ArrayList<>(); List<List<?>> rows = new ArrayList<>();
        for (int c = 0; c < source.getColumnCount(); c++) headings.add(source.getColumnName(c));
        for (int r = 0; r < source.getRowCount(); r++) {
            List<Object> row = new ArrayList<>();
            for (int c = 0; c < source.getColumnCount(); c++) row.add(source.getValueAt(r, c));
            rows.add(row);
        }
        Path path = chooseSave(filename); if (path == null) return;
        if (samePath(path, libraryPath) || samePath(path, files.backupPath(libraryPath))) {
            error("Choose a CSV export path separate from the library XML and backup."); return;
        }
        work(() -> { files.exportCsv(path, headings, rows); return path; }, target -> notice.setText("Exported " + target.toAbsolutePath()));
    }

    private void save(boolean choose, Runnable after) {
        if (busy) return;
        Path path = choose ? chooseSave("library.xml") : libraryPath;
        if (path == null) return;
        if (samePath(path, files.backupPath(libraryPath))) { error("Choose a primary XML file rather than the current backup."); return; }
        boolean movedDataset = !samePath(path, libraryPath);
        Library current = library;
        work(() -> {
            Path parent = path.toAbsolutePath().getParent(); if (parent != null) Files.createDirectories(parent);
            XmlLibraryStorage.save(current, path); return path;
        }, target -> { libraryPath = target; dirty = false; refresh(); notice.setText(movedDataset
                ? "Library saved as a separate dataset. Covers belong to the original file; choose covers again for this dataset."
                : "Library saved."); after.run(); });
    }

    private void openLibrary() {
        confirmUnsaved(() -> {
            JFileChooser chooser = new JFileChooser(); chooser.setDialogTitle("Open library XML");
            if (chooser.showOpenDialog(frame) != JFileChooser.APPROVE_OPTION) return;
            Path target = chooser.getSelectedFile().toPath();
            work(() -> XmlLibraryStorage.load(target), loaded -> { replaceLibrary(loaded); libraryPath = target; dirty = false; refresh(); notice.setText("Library opened."); });
        });
    }

    private void openSampleLibrary() {
        confirmUnsaved(() -> work(files::openSampleLibrary, loaded -> {
            replaceLibrary(loaded);
            libraryPath = files.sampleLibraryPath();
            dirty = false;
            refresh();
            notice.setText("Sample library opened.");
        }));
    }

    private void loadBackup() {
        Path primary = libraryPath, backup = files.backupPath(primary);
        if (!confirm("Load the previous saved backup?\n" + backup.toAbsolutePath() + "\nThe loaded backup will have unsaved changes.")) return;
        confirmUnsaved(() -> work(() -> XmlLibraryStorage.load(backup), loaded -> {
            replaceLibrary(loaded); libraryPath = primary; dirty = true; refresh(); notice.setText("Backup loaded. Save explicitly to keep this version.");
        }));
    }

    private void confirmUnsaved(Runnable next) {
        if (!dirty) { next.run(); return; }
        int result = JOptionPane.showOptionDialog(frame, "Save your library changes before continuing?", "Unsaved changes",
                JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, new String[]{"Save", "Discard", "Cancel"}, "Save");
        if (result == 0) save(false, next); else if (result == 1) next.run();
    }

    private Path chooseSave(String name) {
        JFileChooser chooser = new JFileChooser(); chooser.setSelectedFile(new java.io.File(name));
        if (chooser.showSaveDialog(frame) != JFileChooser.APPROVE_OPTION) return null;
        Path result = chooser.getSelectedFile().toPath();
        String extension = name.endsWith(".csv") ? ".csv" : ".xml";
        if (!result.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(extension)) {
            result = result.resolveSibling(result.getFileName().toString() + extension);
        }
        // Existence checks are disk work and belong to the worker before the write.
        // The chooser's explicit target selection is followed by a universal replace confirmation.
        return confirm("Save to this path? Existing contents at this path may be replaced.\n" + result.toAbsolutePath()) ? result : null;
    }

    private <T> void work(Callable<T> task, Consumer<T> success) {
        if (busy) return;
        busy = true; frame.getGlassPane().setVisible(true); frame.getGlassPane().requestFocusInWindow();
        frame.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception { return task.call(); }
            @Override protected void done() {
                busy = false; frame.getGlassPane().setVisible(false); frame.setCursor(Cursor.getDefaultCursor());
                try { success.accept(get()); }
                catch (Exception ex) {
                    Throwable cause = ex.getCause() == null ? ex : ex.getCause();
                    error(cause.getMessage() == null ? "The operation could not be completed." : cause.getMessage());
                    if (authenticated) refresh();
                    else if (root.getComponentCount() == 0) showSignIn(false);
                }
            }
        }.execute();
    }

    private void replaceLibrary(Library loaded) {
        library = loaded;
        selectedCatalogID = -1;
        selectedMemberID = -1;
        thumbnailCache.clear();
    }

    private void changed(String message) { dirty = true; refresh(); notice.setText(message); }
    private static boolean samePath(Path first, Path second) { return first.toAbsolutePath().normalize().equals(second.toAbsolutePath().normalize()); }
    private void showPage(String name) { currentPage = name; ((CardLayout)pages.getLayout()).show(pages, name); refresh(); styleNavigation(); }
    private void error(String message) { notice.setText(message); JOptionPane.showMessageDialog(frame, message, "LIBRIX", JOptionPane.ERROR_MESSAGE); }
    private boolean confirm(String message) { return JOptionPane.showConfirmDialog(frame, message, "LIBRIX", JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.OK_OPTION; }
    private static String date(Instant time) { return time == null ? "—" : DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm").withZone(ZoneId.of("Asia/Beirut")).format(time); }
    private static boolean validRequired(String a, String b) { return !a.isBlank() && !b.isBlank() && validText(a) && validText(b); }
    private static boolean validText(String text) { return text.codePoints().allMatch(c -> c == 9 || c == 10 || c == 13 || c >= 32 && c <= 0xD7FF || c >= 0xE000 && c <= 0xFFFD || c >= 0x10000 && c <= 0x10FFFF); }
    private static DefaultTableModel model(String... columns) { return new DefaultTableModel(columns, 0) { @Override public boolean isCellEditable(int r, int c) { return false; } }; }
    private static JTable table(DefaultTableModel model) {
        JTable table = new JTable(model); table.setRowHeight(54); table.setAutoCreateRowSorter(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION); table.setFillsViewportHeight(true); table.setShowVerticalLines(false);
        table.setShowHorizontalLines(false); table.setIntercellSpacing(new Dimension(0,0));
        table.setDefaultRenderer(Object.class,new PremiumStyle.TableCells());
        table.getTableHeader().setPreferredSize(new Dimension(0,43));
        table.getColumnModel().getColumn(0).setPreferredWidth(48);
        if (model.getColumnCount()>1) table.getColumnModel().getColumn(1).setPreferredWidth(200);
        table.getTableHeader().setReorderingAllowed(false); return table;
    }
    private static JPanel column() { JPanel panel = new JPanel(); panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS)); return panel; }
    private static JPanel flow(Component... children) { JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 9, 5)); for (Component child : children) panel.add(child); return panel; }
    private static JLabel title(String text, int size) { JLabel label = new JLabel(text); label.setFont(new Font("Segoe UI", Font.BOLD, size)); label.setMaximumSize(new Dimension(Integer.MAX_VALUE, label.getPreferredSize().height)); return label; }
    private static JPanel page(String heading, String subtitle) {
        JPanel panel = new JPanel(new BorderLayout(0, 22)); JPanel top = column(); top.add(title(heading, 29)); top.add(Box.createVerticalStrut(9)); JLabel caption = new JLabel(subtitle); caption.putClientProperty("muted",true);top.add(caption); panel.add(top, BorderLayout.NORTH); return panel;
    }
    private JButton button(String text, Runnable action) {
        JButton button = new PremiumStyle.ActionButton(text);
        button.addActionListener(e -> { if (!busy) action.run(); }); return button;
    }
    private static void labeled(JPanel panel, String label, JComponent field) { panel.add(new JLabel(label)); panel.add(field); panel.add(Box.createVerticalStrut(12)); }
    private static void watch(JTextField field, Runnable action) {
        field.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { action.run(); } public void removeUpdate(DocumentEvent e) { action.run(); }
            public void changedUpdate(DocumentEvent e) { action.run(); }
        });
    }

    private void applyTheme() {
        PremiumStyle.dark=dark;
        Color background = PremiumStyle.background(), foreground = PremiumStyle.text();
        Color surface = PremiumStyle.surface(), accent = PremiumStyle.soft();
        String[] panels = {"Panel", "OptionPane", "Viewport", "ScrollPane", "CheckBox", "Label"};
        for (String key : panels) { UIManager.put(key + ".background", background); UIManager.put(key + ".foreground", foreground); }
        UIManager.put("TextField.background", surface); UIManager.put("TextField.foreground", foreground);
        UIManager.put("PasswordField.background", surface); UIManager.put("PasswordField.foreground", foreground);
        UIManager.put("ComboBox.background", surface); UIManager.put("ComboBox.foreground", foreground);
        UIManager.put("Button.background", accent); UIManager.put("Button.foreground", Color.WHITE);
        UIManager.put("Table.background", surface); UIManager.put("Table.foreground", foreground);
        UIManager.put("Table.selectionBackground", accent); UIManager.put("Table.selectionForeground", foreground);
        UIManager.put("TableHeader.background", surface); UIManager.put("TableHeader.foreground", PremiumStyle.muted());
        UIManager.put("TextArea.background",surface); UIManager.put("TextArea.foreground",foreground);
        UIManager.put("ScrollBar.width",8);
        UIManager.put("ComboBox.selectionBackground",accent); UIManager.put("ComboBox.selectionForeground",foreground);
        UIManager.put("Spinner.background",surface); UIManager.put("Spinner.foreground",foreground);
        UIManager.put("TextField.font",new Font("Segoe UI",Font.PLAIN,13));
        UIManager.put("Label.font",new Font("Segoe UI",Font.PLAIN,12));
        UIManager.put("ComboBox.font",new Font("Segoe UI",Font.PLAIN,12));
        UIManager.put("Button.font",new Font("Segoe UI",Font.BOLD,12));
        SwingUtilities.updateComponentTreeUI(frame);
        themeTree(root, background, foreground, surface, accent);
        loans.getTableHeader().setFont(new Font("Segoe UI",Font.BOLD,11));
        loans.setDefaultRenderer(Object.class,new PremiumStyle.TableCells());
        loans.getTableHeader().setBorder(BorderFactory.createMatteBorder(0,0,1,0,PremiumStyle.line()));
        styleNavigation();
        invalidateTree(root); frame.validate(); root.repaint();
    }

    private void styleNavigation() {
        for (var entry : navigation.entrySet()) {
            boolean selected = entry.getKey().equals(currentPage);
            entry.getValue().setText(entry.getKey());
            entry.getValue().setFont(new Font("Segoe UI", selected ? Font.BOLD : Font.PLAIN, 13));
            entry.getValue().putClientProperty("selected",selected);
            entry.getValue().setBorder(new EmptyBorder(11,15,11,12));
        }
    }

    private static void invalidateTree(Component component) {
        if (component instanceof Container container) for (Component child : container.getComponents()) invalidateTree(child);
        component.invalidate();
    }

    private void themeTree(Component component, Color bg, Color fg, Color surface, Color accent) {
        if (component instanceof PremiumStyle.BrandPanel) return;
        if (component instanceof JComponent jc && Boolean.TRUE.equals(jc.getClientProperty("sidebar"))) {
            themeSidebar(component); return;
        }
        component.setForeground(fg);
        if (component instanceof JButton) component.setBackground(surface);
        else if (component instanceof JTextField || component instanceof JTextArea || component instanceof JTable || component instanceof JComboBox<?>) component.setBackground(surface);
        else component.setBackground(bg);
        if (!(component instanceof JLabel) && !(component instanceof JButton)) component.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        if (component instanceof JComponent jc && Boolean.TRUE.equals(jc.getClientProperty("muted"))) component.setForeground(PremiumStyle.muted());
        if (component instanceof JTextField field) {
            field.setCaretColor(fg);
            if (!(field instanceof PremiumStyle.RoundedSearch)) field.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(PremiumStyle.line()),new EmptyBorder(10,12,10,12)));
        }
        if (component instanceof JTextArea area) { area.setOpaque(false);area.setBorder(new EmptyBorder(8,0,8,0)); }
        if (component instanceof JScrollPane scroll) {
            scroll.setBorder(Boolean.TRUE.equals(scroll.getClientProperty("borderless"))
                    ? BorderFactory.createEmptyBorder() : BorderFactory.createLineBorder(PremiumStyle.line()));
            if (Boolean.TRUE.equals(scroll.getClientProperty("borderless"))) scroll.getVerticalScrollBar().setUI(new PremiumStyle.ScrollBar());
        }
        if (component instanceof Container container) for (Component child : container.getComponents()) themeTree(child, bg, fg, surface, accent);
    }

    private void themeSidebar(Component component) {
        component.setBackground(PremiumStyle.INK); component.setForeground(new Color(165,188,173));
        if (component instanceof JLabel label && label.getText().equals("LIBRIX")) label.setForeground(PremiumStyle.MINT);
        if (component instanceof Container container) for (Component child : container.getComponents()) themeSidebar(child);
    }
}
