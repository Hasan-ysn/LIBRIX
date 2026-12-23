package library.ui;

import library.Library;
import library.LibraryItem;
import library.Loan;
import java.awt.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Read-only overview. All dates in the activity chart are Beirut calendar dates. */
final class DashboardPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    static final ZoneId BEIRUT = ZoneId.of("Asia/Beirut");
    private final JLabel items = value("dashboard-items"), available = value("dashboard-available"),
            members = value("dashboard-members"), active = value("dashboard-active"), overdue = value("dashboard-overdue");
    private final BorrowChart chart = new BorrowChart();
    private final JLabel range = new JLabel();

    DashboardPanel() {
        super(new BorderLayout(0, 22));
        JPanel header = new JPanel(new GridLayout(2,1,0,7));
        JLabel title = new JLabel("Dashboard"); title.setFont(new Font("Segoe UI",Font.BOLD,29));
        header.add(title); header.add(new JLabel("A current view of your library and its lending activity.")); add(header,BorderLayout.NORTH);
        JPanel content = new JPanel(); content.setLayout(new BoxLayout(content,BoxLayout.Y_AXIS));
        JPanel metrics = new JPanel(new GridLayout(1, 5, 12, 0));
        metrics.add(metric("Catalog items",items)); metrics.add(metric("Available items",available)); metrics.add(metric("Members",members));
        metrics.add(metric("Active loans",active)); metrics.add(metric("Overdue loans",overdue));
        metrics.setPreferredSize(new Dimension(650, 102)); metrics.setMaximumSize(new Dimension(Integer.MAX_VALUE, 102));
        content.add(metrics); content.add(Box.createVerticalStrut(20));
        JPanel activity = new PremiumStyle.Card(); activity.setLayout(new BorderLayout(0,12));
        JPanel chartHeader = new JPanel(new GridLayout(2,1,0,6)); chartHeader.setOpaque(false);
        JLabel caption = new JLabel("Borrowing activity");caption.setFont(new Font("Segoe UI",Font.BOLD,18));chartHeader.add(caption);chartHeader.add(range);
        activity.add(chartHeader,BorderLayout.NORTH);activity.add(chart);
        activity.setPreferredSize(new Dimension(650, 248));activity.setMaximumSize(new Dimension(Integer.MAX_VALUE, 248));content.add(activity);
        JScrollPane scroll = new JScrollPane(content,ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.putClientProperty("borderless",true);scroll.setBorder(null);scroll.getVerticalScrollBar().setUnitIncrement(24);add(scroll);
    }

    void refresh(Library library, LocalDate today) {
        List<LibraryItem> catalog = library.getItems(); List<Loan> history = library.getLoanHistory();
        items.setText(String.valueOf(catalog.size())); available.setText(String.valueOf(catalog.stream().filter(LibraryItem::isAvailable).count()));
        members.setText(String.valueOf(library.getMembers().size()));active.setText(String.valueOf(history.stream().filter(Loan::isActive).count()));
        overdue.setText(String.valueOf(library.getOverdueLoans().size()));
        LocalDate first=today.minusDays(6);int[] counts=new int[7];
        for(Loan loan:history) {
            LocalDate date=loan.getBorrowedAt().atZone(BEIRUT).toLocalDate();
            long index=java.time.temporal.ChronoUnit.DAYS.between(first,date);
            if(index>=0&&index<7)counts[(int)index]++;
        }
        List<LocalDate> dates=new ArrayList<>();for(int i=0;i<7;i++)dates.add(first.plusDays(i));
        chart.setData(dates,counts);
        range.setText("Last 7 dates in Beirut / borrow transactions, including returned loans");
        repaint();
    }

    private static JLabel value(String name) {JLabel label=new JLabel("0");label.setName(name);label.setFont(new Font("Segoe UI",Font.BOLD,30));return label;}
    private static JPanel metric(String title,JLabel value) {
        JPanel card = new PremiumStyle.Card();
        card.setBorder(new EmptyBorder(16, 12, 16, 12));
        card.setLayout(new BorderLayout(0, 8));
        JLabel label = new JLabel(title);
        label.setLabelFor(value);value.getAccessibleContext().setAccessibleName(title);card.add(label,BorderLayout.NORTH);card.add(value);return card;
    }

    private static final class BorrowChart extends JPanel {
        private static final long serialVersionUID=1L;
        private transient List<LocalDate> dates=List.of();private int[] counts=new int[0];
        BorrowChart(){setName("dashboard-borrow-chart");setOpaque(false);setPreferredSize(new Dimension(600,200));}
        void setData(List<LocalDate> dates,int[] counts){
            this.dates=List.copyOf(dates);this.counts=counts.clone();
            StringBuilder description=new StringBuilder("Borrow transactions by Beirut date: ");
            for(int i=0;i<dates.size();i++)description.append(dates.get(i)).append(": ").append(counts[i]).append("; ");
            getAccessibleContext().setAccessibleName("Borrowing activity, last seven Beirut dates");
            getAccessibleContext().setAccessibleDescription(description.toString());repaint();
        }
        @Override protected void paintComponent(Graphics graphics){
            super.paintComponent(graphics);if(counts.length==0)return;
            Graphics2D g=(Graphics2D)graphics.create();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            int left=28,top=24,bottom=getHeight()-30,width=Math.max(70,getWidth()-left-14),height=Math.max(20,bottom-top),max=1;
            for(int count:counts)max=Math.max(max,count);
            g.setFont(new Font("Segoe UI",Font.PLAIN,11));g.setColor(PremiumStyle.line());g.drawLine(left,top,left+width,top);g.drawLine(left,bottom,left+width,bottom);
            g.setColor(PremiumStyle.muted());g.drawString(String.valueOf(max),2,top+4);g.drawString("0",9,bottom+4);
            DateTimeFormatter format=DateTimeFormatter.ofPattern("MMM d");
            for(int i=0;i<7;i++){
                int center=left+(2*i+1)*width/14,barWidth=Math.max(12,Math.min(44,width/12)),barHeight=(int)((long)counts[i]*height/max);
                g.setColor(PremiumStyle.dark?PremiumStyle.MINT:new Color(47,112,76));
                if(barHeight>0)g.fillRoundRect(center-barWidth/2,bottom-barHeight,barWidth,barHeight,8,8);
                g.setColor(PremiumStyle.text());String count=String.valueOf(counts[i]);g.drawString(count,center-g.getFontMetrics().stringWidth(count)/2,Math.max(14,bottom-barHeight-7));
                g.setColor(PremiumStyle.muted());String date=dates.get(i).format(format);g.drawString(date,center-g.getFontMetrics().stringWidth(date)/2,bottom+20);
            }
            g.dispose();
        }
    }
}
