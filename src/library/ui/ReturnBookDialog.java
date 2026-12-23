package library.ui;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import library.Loan;

/** Optional rating and return confirmation in one step; cancelling never changes a loan. */
final class ReturnBookDialog extends JDialog {
    private static final long serialVersionUID=1L;
    private final PremiumStyle.ActionButton[] stars=new PremiumStyle.ActionButton[5];
    private final JLabel status=new JLabel();
    private int rating;
    private boolean accepted;

    ReturnBookDialog(JFrame owner,Loan loan,Consumer<JComponent> theme){
        super(owner,"Return book",true);setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        JPanel content=new PremiumStyle.Card();content.setLayout(new BorderLayout(0,20));content.setBorder(new EmptyBorder(26,28,24,28));setContentPane(content);
        JPanel heading=new JPanel(new GridLayout(0,1,0,8));heading.setOpaque(false);
        JLabel title=new JLabel("Return this book?");title.setFont(new Font("Segoe UI",Font.BOLD,24));heading.add(title);
        JLabel book=new JLabel(loan.getItemTitleSnapshot());book.putClientProperty("html.disable",true);book.setToolTipText(loan.getItemTitleSnapshot());heading.add(book);
        JLabel member=new JLabel("Borrowed by "+loan.getMemberNameSnapshot()+" (#"+loan.getMemberID()+")");member.putClientProperty("html.disable",true);heading.add(member);
        JLabel fee=new JLabel("Late fee: "+LateFeeView.amount(loan,java.time.Instant.now()));fee.setName("return-late-fee");heading.add(fee);content.add(heading,BorderLayout.NORTH);
        JPanel feedback=new JPanel(new BorderLayout(0,12));feedback.setOpaque(false);feedback.add(new JLabel("Rate this book (optional)"),BorderLayout.NORTH);
        JPanel row=new JPanel(new GridLayout(1,5,9,0));row.setOpaque(false);
        for(int i=0;i<5;i++){
            int value=i+1;PremiumStyle.ActionButton star=new PremiumStyle.ActionButton("\u2605");stars[i]=star;star.setName("rating-star-"+value);star.getAccessibleContext().setAccessibleName(value+(value==1?" star":" stars"));
            star.setToolTipText("Rate "+value+" out of 5");star.setFont(new Font("Segoe UI Symbol",Font.PLAIN,28));star.setPreferredSize(new Dimension(62,58));star.addActionListener(e->setRating(value));row.add(star);
        }
        feedback.add(row);
        JPanel info=new JPanel(new BorderLayout(10,0));info.setOpaque(false);status.setName("rating-selection-status");info.add(status);
        JButton clear=new PremiumStyle.ActionButton("Clear rating");clear.addActionListener(e->setRating(0));info.add(clear,BorderLayout.EAST);feedback.add(info,BorderLayout.SOUTH);content.add(feedback);
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.RIGHT,10,0));actions.setOpaque(false);
        JButton cancel=new PremiumStyle.ActionButton("Cancel");cancel.addActionListener(e->dispose());
        JButton confirm=new PremiumStyle.ActionButton("OK");confirm.setName("return-book-confirm");((PremiumStyle.ActionButton)confirm).variant("primary");confirm.addActionListener(e->{accepted=true;dispose();});actions.add(cancel);actions.add(confirm);content.add(actions,BorderLayout.SOUTH);
        getRootPane().setDefaultButton(confirm);getRootPane().registerKeyboardAction(e->dispose(),KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE,0),JComponent.WHEN_IN_FOCUSED_WINDOW);
        theme.accept(content);setRating(0);pack();setMinimumSize(new Dimension(520,460));setSize(Math.max(560,getWidth()),Math.max(460,getHeight()));setLocationRelativeTo(owner);
    }
    private void setRating(int value){rating=value;for(int i=0;i<5;i++){stars[i].variant(i<value?"primary":"secondary");stars[i].getAccessibleContext().setAccessibleDescription(i<value?"Selected":"Not selected");}status.setText(value==0?"No rating selected.":value+" / 5 stars selected.");}
    /** -1 means cancelled, 0 means return without a rating. */
    int showRating(){setVisible(true);return accepted?rating:-1;}
}
