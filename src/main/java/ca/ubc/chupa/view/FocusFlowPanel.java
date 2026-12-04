package ca.ubc.chupa.view;

import javax.swing.*;
import java.awt.*;
import java.util.Arrays;
import java.util.Objects;
import java.util.function.Consumer;

/** Progressive 10-question UI; no scoring or fake recommendations. */
public final class FocusFlowPanel extends JPanel {
    private static final Color BG = new Color(0xF6F8FC), INK = new Color(0x183149),
            BLUE = new Color(0x2768B3), MINT = new Color(0xE3F4EC), MUTED = new Color(0x6C8092);
    private static final String[][] QUESTIONS = {
        {"How are you studying today?", "First, let's find the right kind of space.", "Just me", "With a group", "A little of both"},
        {"What helps you focus?", "Every good session has its own soundtrack.", "As quiet as possible", "A little background sound", "I don't mind the noise"},
        {"Do you need somewhere to charge?", "Battery anxiety is not part of the plan.", "An outlet is essential", "An outlet would be nice", "No outlet needed"},
        {"What about crowds?", "How much company feels comfortable?", "As uncrowded as possible", "A few people are fine", "Busy spaces are okay"},
        {"Which atmosphere feels like you?", "Choose a setting you'd want to stay in.", "A tucked-away corner", "A bright open space", "Surprise me"},
        {"How long are you settling in?", "A quick reset or a long study session?", "Under an hour", "One or two hours", "Deep-work afternoon"},
        {"What are you working on?", "The right space makes the task easier.", "Reading or solo work", "Discussing a project", "A bit of everything"},
        {"What matters most today?", "Tell us where to put more emphasis.", "Quietness", "Lower crowding", "Useful amenities"},
        {"How adventurous are you?", "The campus is bigger than its usual favorites.", "A familiar location", "Somewhere new", "A hidden gem"},
        {"One last thing.", "What does a perfect study session feel like?", "Total focus", "Convenience", "A balanced experience"}
    };
    private final int[] responses = new int[10];
    private int position = 0;
    private Consumer<FocusAnswers> onComplete = a -> {};
    private Runnable onExit = () -> {};
    private final JPanel center = new JPanel(new GridBagLayout());
    public FocusFlowPanel() {
        Arrays.fill(responses, -1);
        setLayout(new BorderLayout());setBackground(BG);
        JPanel heading = new JPanel(new BorderLayout());heading.setOpaque(false);
        heading.setBorder(BorderFactory.createEmptyBorder(30,60,18,60));
        heading.add(text("CHUPA   /   FIND MY SPOT",13,Font.BOLD,BLUE),BorderLayout.WEST);
        JButton quit = button("Back to Discover",false);quit.addActionListener(e -> onExit.run());
        heading.add(quit,BorderLayout.EAST);add(heading,BorderLayout.NORTH);
        center.setOpaque(false);
        center.setPreferredSize(new Dimension(900,690));
        JScrollPane scroll = new JScrollPane(center, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);scroll.getViewport().setBackground(BG);
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        add(scroll,BorderLayout.CENTER);render();
    }
    public void setOnComplete(Consumer<FocusAnswers> c) { onComplete = Objects.requireNonNull(c); }
    public void setOnExit(Runnable r) { onExit = Objects.requireNonNull(r); }
    public void reset() { Arrays.fill(responses,-1);position=0;render(); }
    public int getStep() { return position; }
    private void render() {
        center.removeAll();
        JPanel card = new JPanel(new BorderLayout(0,28));card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xE5EAF2),1,true),
                BorderFactory.createEmptyBorder(45,55,44,55)));
        card.setPreferredSize(new Dimension(820,600));
        JPanel head = new JPanel();head.setOpaque(false);head.setLayout(new BoxLayout(head,BoxLayout.Y_AXIS));
        head.add(text(String.format("BUILD YOUR STUDY PROFILE     %02d / 10",position+1),13,Font.BOLD,BLUE));
        head.add(Box.createVerticalStrut(20));
        JComponent progress = new JComponent() {
            @Override protected void paintComponent(Graphics gr){Graphics2D g=(Graphics2D)gr.create();
                g.setColor(new Color(0xE7EDF4));g.fillRoundRect(0,0,getWidth(),7,8,8);
                g.setColor(new Color(0x1AA27F));g.fillRoundRect(0,0,getWidth()*(position+1)/10,7,8,8);g.dispose();}
        };progress.setPreferredSize(new Dimension(600,7));progress.setMaximumSize(new Dimension(Integer.MAX_VALUE,7));
        head.add(progress);head.add(Box.createVerticalStrut(35));
        head.add(text(QUESTIONS[position][0],36,Font.BOLD,INK));head.add(Box.createVerticalStrut(12));
        head.add(text(QUESTIONS[position][1],16,Font.PLAIN,MUTED));head.add(Box.createVerticalStrut(30));
        JPanel choices = new JPanel(new GridLayout(3,1,0,13));choices.setOpaque(false);
        for(int i=0;i<3;i++){
            final int choice = i;
            JButton b = button(QUESTIONS[position][i+2],responses[position]==i);
            b.setHorizontalAlignment(SwingConstants.LEFT);
            b.setFont(ChupaTheme.font(17,true));
            b.setPreferredSize(new Dimension(600,60));
            b.addActionListener(e -> {responses[position]=choice;render();});
            choices.add(b);
        }
        choices.setMaximumSize(new Dimension(Integer.MAX_VALUE,220));head.add(choices);
        card.add(head,BorderLayout.CENTER);
        JPanel bottom = new JPanel(new BorderLayout());bottom.setOpaque(false);
        JButton back=button(position==0?"Start over":"Previous",false);
        back.addActionListener(e->{if(position==0)reset();else{position--;render();}});
        JButton next=button(position==9?"Show my matches  >":"Continue  >",true);
        next.setEnabled(responses[position]>=0);
        next.addActionListener(e->{
            if (responses[position] < 0) return;
            if (position == 9) onComplete.accept(new FocusAnswers(responses));
            else {position++;render();}
        });
        bottom.add(back,BorderLayout.WEST);bottom.add(next,BorderLayout.EAST);
        card.add(bottom,BorderLayout.SOUTH);
        center.add(card,new GridBagConstraints());center.revalidate();center.repaint();
    }
    private static JLabel text(String s,int size,int style,Color c){
        JLabel label=new JLabel(s);label.setFont(ChupaTheme.font(size,style==Font.BOLD));
        label.setForeground(c);label.setAlignmentX(Component.LEFT_ALIGNMENT);return label;
    }
    private static JButton button(String s,boolean selected){
        JButton b=new JButton(s);b.setFont(ChupaTheme.font(14,true));
        b.setOpaque(true);b.setForeground(selected?Color.WHITE:INK);
        b.setBackground(selected?BLUE:Color.WHITE);b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setFocusPainted(false);b.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(selected?BLUE:new Color(0xDDE5EF),1,true),
                BorderFactory.createEmptyBorder(13,22,13,22)));return b;
    }
}
