package library.ui;

import library.*;
import library.desktop.DesktopFiles;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

/** Select one member and a batch within their remaining three-item allowance. */
final class BorrowDialog extends JDialog {
    private static final long serialVersionUID=1L;
    record Selection(int memberID,List<Integer> itemIDs) {
        Selection { itemIDs=List.copyOf(itemIDs); }
    }
    private final JList<Member> members;
    private final transient Library library;
    private final ItemGrid grid=new ItemGrid();
    private final transient Map<Integer,JToggleButton> buttons=new LinkedHashMap<>();
    private final transient Set<Integer> requested=new HashSet<>();
    private final transient List<SwingWorker<?,?>> workers=new ArrayList<>();
    private final JButton confirm=new PremiumStyle.ActionButton("Borrow");
    private final transient Set<Integer> selectedIDs=new java.util.LinkedHashSet<>();
    private final transient Map<Integer,Integer> activeCounts=new LinkedHashMap<>();
    private final JLabel status=new JLabel("Select a member to see their remaining allowance.");
    private final JProgressBar progress=new JProgressBar(0,3);
    private transient Selection selection;

    BorrowDialog(JFrame owner,Library library,DesktopFiles files,Path dataset,Consumer<JComponent> theme) {
        super(owner,"Borrow an item",true);
        this.library=library;
        for(Loan loan:library.getLoanHistory())if(loan.isActive())activeCounts.merge(loan.getMemberID(),1,Integer::sum);
        status.setName("borrow-selection-status");progress.setName("borrow-selection-progress");
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        JPanel content=new JPanel(new BorderLayout(20,18));content.setBorder(new EmptyBorder(24,24,20,24));setContentPane(content);
        JPanel heading=new JPanel(new GridLayout(2,1,0,8));JLabel title=new JLabel("Borrow an item");title.setFont(new Font("Segoe UI",Font.BOLD,24));heading.add(title);
        heading.add(new JLabel("Choose a member and up to three items in total. New loans use "+library.getLoanPeriodDays()+" days."));content.add(heading,BorderLayout.NORTH);
        DefaultListModel<Member> model=new DefaultListModel<>();for(Member member:library.getMembers())model.addElement(member);
        members=new JList<>(model);members.setName("borrow-members");members.getAccessibleContext().setAccessibleName("Choose a member by name and ID");members.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);members.setFixedCellHeight(58);
        members.setCellRenderer((list,member,index,selected,focus)->{
            JLabel label=new JLabel(member.getName()+"  (#"+member.getMemberID()+")");label.putClientProperty("html.disable", true);label.setOpaque(true);label.setBorder(new EmptyBorder(12,12,12,12));label.setFont(new Font("Segoe UI",Font.PLAIN,13));
            label.setBackground(selected?PremiumStyle.soft():PremiumStyle.surface());label.setForeground(PremiumStyle.text());return label;
        });
        JPanel memberPane=new JPanel(new BorderLayout(0,10));memberPane.setPreferredSize(new Dimension(250,350));memberPane.add(new JLabel("Member"),BorderLayout.NORTH);memberPane.add(new JScrollPane(members));
        JPanel itemPane=new JPanel(new BorderLayout(0,10));itemPane.add(new JLabel("Available items"),BorderLayout.NORTH);
        for(LibraryItem item:library.getItems())if(item.isAvailable()) {
            ItemButton button=new ItemButton("<html><div style='width:130px;text-align:center'>"+escape(item.getTitle())+"<br><small>"+(item instanceof Book?"Book":item instanceof Magazine?"Magazine":"Item")+" / #"+item.getItemID()+"</small></div></html>");
            button.setName("borrow-item-"+item.getItemID());button.getAccessibleContext().setAccessibleName(item.getTitle()+", item #"+item.getItemID());button.setToolTipText(item.getTitle());button.setIcon(placeholder());button.setEnabled(false);buttons.put(item.getItemID(),button);grid.add(button);
            button.addActionListener(e->{
                if(button.isSelected()) {
                    if(selectedIDs.size()>=remaining())button.setSelected(false);
                    else selectedIDs.add(item.getItemID());
                } else selectedIDs.remove(item.getItemID());
                updateConfirm();
            });
        }
        JScrollPane itemScroll=new JScrollPane(grid,ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);itemScroll.getVerticalScrollBar().setUnitIncrement(24);itemScroll.putClientProperty("borderless",true);itemPane.add(itemScroll);
        JPanel choices=new JPanel(new BorderLayout(20,0));choices.add(memberPane,BorderLayout.WEST);choices.add(itemPane);content.add(choices);
        JPanel footer=new JPanel(new BorderLayout(18,8));
        JPanel allowance=new JPanel(new BorderLayout(0,6));allowance.add(status,BorderLayout.NORTH);allowance.add(progress);footer.add(allowance);
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.RIGHT,10,0));JButton cancel=new PremiumStyle.ActionButton("Cancel");cancel.addActionListener(e->dispose());actions.add(cancel);actions.add(confirm);footer.add(actions,BorderLayout.EAST);content.add(footer,BorderLayout.SOUTH);
        ((PremiumStyle.ActionButton)confirm).variant("primary");confirm.setEnabled(false);confirm.addActionListener(e->{if(members.getSelectedValue()!=null&&!selectedIDs.isEmpty()&&selectedIDs.size()<=remaining()){selection=new Selection(members.getSelectedValue().getMemberID(),new ArrayList<>(selectedIDs));dispose();}});
        members.addListSelectionListener(e->{if(!e.getValueIsAdjusting()){
            selectedIDs.clear();for(JToggleButton button:buttons.values())button.setSelected(false);updateConfirm();
        }});
        getRootPane().setDefaultButton(confirm);getRootPane().registerKeyboardAction(e->dispose(),KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE,0),JComponent.WHEN_IN_FOCUSED_WINDOW);
        theme.accept(content);updateConfirm();
        setMinimumSize(new Dimension(760,520));setSize(Math.min(920,owner.getWidth()-40),Math.min(660,owner.getHeight()-40));setLocationRelativeTo(owner);
        Runnable load=()->loadVisible(files,dataset);
        itemScroll.getViewport().addChangeListener(e->load.run());addComponentListener(new ComponentAdapter(){@Override public void componentShown(ComponentEvent e){load.run();}});
        addWindowListener(new WindowAdapter(){@Override public void windowClosed(WindowEvent e){for(SwingWorker<?,?> worker:workers)worker.cancel(true);}});
    }

    Selection showSelection(){setVisible(true);return selection;}
    private int remaining(){Member member=members.getSelectedValue();return member==null?0:library.getRemainingLoanSlots(member.getMemberID());}
    private void updateConfirm(){
        Member member=members.getSelectedValue();int remaining=remaining();
        confirm.setEnabled(member!=null&&!selectedIDs.isEmpty()&&selectedIDs.size()<=remaining);
        for(var entry:buttons.entrySet())entry.getValue().setEnabled(member!=null&&(selectedIDs.contains(entry.getKey())||selectedIDs.size()<remaining));
        progress.setMaximum(Math.max(1,remaining));progress.setValue(selectedIDs.size());
        progress.setForeground(PremiumStyle.dark?PremiumStyle.MINT:new Color(47,112,76));progress.setBackground(PremiumStyle.soft());
        status.setText(member==null?"Select a member to see their allowance.":remaining==0?activeCounts.getOrDefault(member.getMemberID(),0)+" active items / Return an item first.":
                activeCounts.getOrDefault(member.getMemberID(),0)+" active / "+selectedIDs.size()+" selected / "+(remaining-selectedIDs.size())+" slots left");
        progress.getAccessibleContext().setAccessibleDescription(status.getText());
    }
    private static Icon placeholder() {
        Icon original=PremiumStyle.placeholderCover();
        return new Icon(){public int getIconWidth(){return 130;}public int getIconHeight(){return 165;}
            public void paintIcon(Component c,Graphics graphics,int x,int y){Graphics2D g=(Graphics2D)graphics.create();g.translate(x,y);g.scale(130.0/original.getIconWidth(),165.0/original.getIconHeight());original.paintIcon(c,g,0,0);g.dispose();}};
    }
    private static String escape(String text) {
        return text == null || text.isBlank() ? "Untitled item"
                : text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
    private void loadVisible(DesktopFiles files,Path dataset) {
        if(!isShowing())return;Rectangle visible=grid.getVisibleRect();List<Integer> ids=new ArrayList<>();
        for(var entry:buttons.entrySet())if(entry.getValue().getBounds().intersects(visible)&&requested.add(entry.getKey()))ids.add(entry.getKey());
        if(ids.isEmpty())return;
        SwingWorker<Map<Integer,ImageIcon>,Void> worker=new SwingWorker<>() {
            @Override protected Map<Integer,ImageIcon> doInBackground(){Map<Integer,ImageIcon> images=new LinkedHashMap<>();for(int id:ids){if(isCancelled())break;try{images.put(id,files.loadCover(dataset,id,130,165));}catch(Exception ignored){images.put(id,null);}}return images;}
            @Override protected void done(){if(!isDisplayable()||isCancelled())return;try{for(var entry:get().entrySet())if(entry.getValue()!=null)buttons.get(entry.getKey()).setIcon(entry.getValue());}catch(Exception ignored){/* Keep placeholders for unavailable covers. */}workers.remove(this);}
        };workers.add(worker);worker.execute();
    }

    private static final class ItemButton extends JToggleButton {
        private static final long serialVersionUID=1L;
        ItemButton(String text){super(text);setContentAreaFilled(false);setOpaque(false);setBorderPainted(false);setFocusPainted(false);setBorder(new EmptyBorder(12,10,12,10));setHorizontalTextPosition(CENTER);setVerticalTextPosition(BOTTOM);setIconTextGap(9);setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));setRolloverEnabled(true);addChangeListener(e->repaint());}
        @Override protected void paintComponent(Graphics graphics){Graphics2D g=(Graphics2D)graphics.create();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setColor(isSelected()?PremiumStyle.soft():PremiumStyle.surface());g.fillRoundRect(1,1,getWidth()-3,getHeight()-3,18,18);g.setColor(isSelected()||hasFocus()?PremiumStyle.dark?PremiumStyle.MINT:new Color(47,112,76):PremiumStyle.line());g.setStroke(new BasicStroke(isSelected()||hasFocus()?2:1));g.drawRoundRect(1,1,getWidth()-3,getHeight()-3,18,18);if(!isEnabled()){g.setColor(new Color(PremiumStyle.surface().getRed(),PremiumStyle.surface().getGreen(),PremiumStyle.surface().getBlue(),150));g.fillRoundRect(1,1,getWidth()-3,getHeight()-3,18,18);}g.dispose();setForeground(isEnabled()?PremiumStyle.text():PremiumStyle.muted());super.paintComponent(graphics);}
    }
    private static final class ItemGrid extends JPanel implements Scrollable {
        private static final long serialVersionUID=1L;
        ItemGrid(){setLayout(null);setOpaque(false);}
        private int columns(){int width=getParent() instanceof JViewport v?v.getWidth():getWidth();return Math.max(1,(width+12)/180);}
        @Override public Dimension getPreferredSize(){return new Dimension(350,((getComponentCount()+columns()-1)/columns())*285);}
        @Override public void doLayout(){int columns=columns(),width=Math.max(1,(getWidth()-(columns-1)*12)/columns);for(int i=0;i<getComponentCount();i++)getComponent(i).setBounds((i%columns)*(width+12),(i/columns)*285,width,273);}
        public Dimension getPreferredScrollableViewportSize(){return new Dimension(500,400);}public int getScrollableUnitIncrement(Rectangle r,int o,int d){return 24;}public int getScrollableBlockIncrement(Rectangle r,int o,int d){return Math.max(24,r.height-30);}public boolean getScrollableTracksViewportWidth(){return true;}public boolean getScrollableTracksViewportHeight(){return false;}
    }
}
