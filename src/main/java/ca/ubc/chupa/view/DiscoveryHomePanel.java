package ca.ubc.chupa.view;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * CHUPA's cinematic, focused entry experience.  All interactions are ordinary
 * Swing controls.  This class consumes no server data and never calculates
 * recommendations: it only routes students to the existing Explore / Match pages.
 */
public final class DiscoveryHomePanel extends JPanel {
    private static final Color INK = new Color(0x071522);
    private static final Color MINT = new Color(0x8BF3BE);
    private final JLabel count = text("A BETTER WAY TO STUDY AT UBC", 11, true, MINT);
    private final LampStage scene = new LampStage();
    private Runnable browse = () -> {};
    private Runnable match = () -> {};
    private Consumer<String> selection = ignored -> {};
    private Consumer<String> intent = ignored -> {};

    public DiscoveryHomePanel() {
        setLayout(new BorderLayout());
        setOpaque(true); setBackground(INK);
        add(scene, BorderLayout.CENTER);
        scene.findButton.addActionListener(e -> match.run());
        scene.exploreButton.addActionListener(e -> browse.run());
    }

    public void onBrowse(Runnable cb) { browse = Objects.requireNonNull(cb); }
    public void onMatch(Runnable cb) { match = Objects.requireNonNull(cb); }
    public void onSelect(Consumer<String> cb) { selection = Objects.requireNonNull(cb); }
    public void onIntent(Consumer<String> cb) { intent = Objects.requireNonNull(cb); }
    public void updateSpaces(List<SpotDisplay> spaces) {
        Objects.requireNonNull(spaces);
        count.setText(spaces.isEmpty() ? "MADE FOR STUDENTS AT UBC"
                : spaces.size() + " STUDY SPACES  ·  ONE PLACE TO START");
    }

    /** For small standalone checks; does not expose mutation of application data. */
    public boolean isLampOn() { return scene.targetLight == 1.0; }
    public void toggleLamp() { scene.switchLamp(); }

    private static JLabel text(String value, int size, boolean bold, Color color) {
        JLabel label = new JLabel(value);
        label.setFont(ChupaTheme.font(size,bold));
        label.setForeground(color);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    private static final class Capsule extends JButton {
        private final Color fill;
        private final Color foreground;
        private final Color outline;
        private boolean hover;
        Capsule(String caption,Color fill,Color foreground,Color outline) {
            super(caption);
            this.fill = fill; this.foreground = foreground; this.outline = outline;
            setFont(ChupaTheme.font(15,true)); setForeground(foreground);
            setBorder(BorderFactory.createEmptyBorder(17,28,17,28));
            setBorderPainted(false); setContentAreaFilled(false);setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter(){
                @Override public void mouseEntered(MouseEvent e){hover=true;repaint();}
                @Override public void mouseExited(MouseEvent e){hover=false;repaint();}
            });
        }
        @Override protected void paintComponent(Graphics graphics){
            Graphics2D g=(Graphics2D)graphics.create();ChupaTheme.quality(g);
            int inset=2;
            Color bg=hover?blend(fill,Color.WHITE,.10):fill;
            g.setColor(bg);g.fillRoundRect(inset,inset,getWidth()-2*inset,getHeight()-2*inset,64,64);
            if(outline!=null){g.setStroke(new BasicStroke(1.25f));g.setColor(outline);
                g.drawRoundRect(inset,inset,getWidth()-2*inset-1,getHeight()-2*inset-1,64,64);}
            g.dispose();super.paintComponent(graphics);
        }
    }

    /** Layered scene with a real, clickable lamp and smooth light-on animation. */
    private final class LampStage extends JPanel {
        private final BufferedImage litImage = load("/chupa/hero/study-lamp-on.jpg");
        private final BufferedImage dimImage = load("/chupa/hero/study-lamp-off.jpg");
        private final JPanel words = new JPanel();
        private final JLabel headline = text("<html>Turn on your<br><font color='#8BF3BE'>focus.</font></html>",69,true,Color.WHITE);
        private final JLabel sub = text("Less searching. More studying.",22,false,new Color(0xE1EAF3));
        private final JButton findButton = new Capsule("Find my spot   →",new Color(0x06A678),Color.WHITE,null);
        private final JButton exploreButton = new Capsule("Explore campus",new Color(0x273447),Color.WHITE,new Color(0x8B96A5));
        private final JButton lampButton = new JButton();
        private final JButton lightToggle = new Capsule("Switch the light  ↗",new Color(0x213448),Color.WHITE,new Color(0x657A89));
        private final JLabel small = text("ONE CAMPUS. A PLACE FOR EVERY KIND OF FOCUS.",11,true,new Color(0xA9C0CB));
        private double light = 0.0, targetLight = 0.0, fromLight = 0.0;
        private long startedAt;
        private final Timer animation;
        private boolean didAutoStart;

        LampStage(){
            setLayout(null);setOpaque(true);setBackground(INK);
            words.setOpaque(false);words.setLayout(new BoxLayout(words,BoxLayout.Y_AXIS));
            words.add(text("CAMPUS HUB  /  UNLOCK YOUR FOCUS",12,true,MINT));
            words.add(Box.createVerticalStrut(22));words.add(headline);
            words.add(Box.createVerticalStrut(24));words.add(sub);
            words.add(Box.createVerticalStrut(34));
            JPanel actions=new JPanel(new FlowLayout(FlowLayout.LEFT,12,0));actions.setOpaque(false);
            actions.setAlignmentX(Component.LEFT_ALIGNMENT);
            actions.add(findButton);actions.add(exploreButton);
            words.add(actions);words.add(Box.createVerticalStrut(35));
            words.add(count);
            add(words);
            lightToggle.setToolTipText("Turn the desk light on or off");
            lightToggle.addActionListener(e -> switchLamp());add(lightToggle);
            small.setHorizontalAlignment(SwingConstants.CENTER);add(small);
            lampButton.setBorderPainted(false);lampButton.setContentAreaFilled(false);
            lampButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            lampButton.setToolTipText("Click the lamp switch to toggle the light");
            lampButton.getAccessibleContext().setAccessibleName("Toggle desk lamp");
            lampButton.addActionListener(e -> switchLamp());add(lampButton);
            animation=new Timer(16,e->tick());animation.setCoalesce(true);
            // The first arrival begins dark. The lamp visibly turns on after a beat.
            addHierarchyListener(e -> {
                if((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED)!=0 && isShowing() && !didAutoStart){
                    didAutoStart=true;
                    Timer begin=new Timer(580,ev->{
                        ((Timer)ev.getSource()).stop();fadeTo(1.0);
                    });begin.setRepeats(false);begin.start();
                }
            });
        }
        @Override public void doLayout(){
            super.doLayout();
            int w=getWidth(),h=getHeight();
            boolean compact=w<1060;
            headline.setFont(ChupaTheme.font(compact?49:69,true));
            sub.setFont(ChupaTheme.font(compact?17:22,false));
            int left=compact?33:Math.max(64,w/17);
            int wordsWidth=Math.min(compact?590:715,Math.max(440,w*57/100));
            int wordsHeight=compact?395:454;
            words.setBounds(left,Math.max(45,(h-wordsHeight)/2-8),wordsWidth,wordsHeight);
            lightToggle.setBounds(Math.max(15,w-234),Math.max(15,h-88),196,53);
            small.setBounds(left,Math.max(16,h-55),Math.min(535,w-310),25);
            if(litImage!=null){
                double scale=Math.max(w/(double)litImage.getWidth(),h/(double)litImage.getHeight());
                double ox=(w-litImage.getWidth()*scale)/2;
                double oy=(h-litImage.getHeight()*scale)/2;
                // Geometry is anchored to the photographed switch on the lamp base.
                int bx=(int)Math.round(ox+1340*scale),by=(int)Math.round(oy+713*scale);
                lampButton.setBounds(bx-58,by-35,116,78);
            }else lampButton.setBounds(w-300,h-160,125,90);
        }
        private void switchLamp(){fadeTo(targetLight>.5?0:1);}
        private void fadeTo(double target){
            fromLight=light;targetLight=target;startedAt=System.nanoTime();
            if(!animation.isRunning())animation.start();
        }
        private void tick(){
            double t=Math.min(1.0,(System.nanoTime()-startedAt)/650_000_000.0);
            double smooth=t*t*(3-2*t);
            light=fromLight+(targetLight-fromLight)*smooth;
            repaint();
            if(t>=1){light=targetLight;animation.stop();}
        }
        @Override protected void paintComponent(Graphics graphics){
            super.paintComponent(graphics);
            Graphics2D g=(Graphics2D)graphics.create();ChupaTheme.quality(g);
            int w=getWidth(),h=getHeight();
            if(litImage!=null && dimImage!=null){
                drawCover(g,dimImage,w,h);
                g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,(float)light));
                drawCover(g,litImage,w,h);
                g.setComposite(AlphaComposite.SrcOver);
            }else{
                g.setPaint(new GradientPaint(0,0,new Color(0x081826),w,h,new Color(0x13334C)));
                g.fillRect(0,0,w,h);
            }
            // A real translucent layer (not text baked into an image) preserves readability.
            float cutoff=w<1050?.77f:.70f;
            g.setPaint(new java.awt.LinearGradientPaint(0,0,w*cutoff,0,
                    new float[]{0,.55f,1},new Color[]{
                        new Color(4,13,25,232),new Color(4,13,25,195),new Color(4,13,25,0)}));
            g.fillRect(0,0,w,h);
            // Quiet gradient at the bottom ties the scene to the rest of the app.
            g.setPaint(new GradientPaint(0,h-100,new Color(5,13,21,0),0,h,new Color(5,13,21,175)));
            g.fillRect(0,h-100,w,100);
            g.dispose();
        }
        private void drawCover(Graphics2D g,BufferedImage image,int w,int h){
            double scale=Math.max(w/(double)image.getWidth(),h/(double)image.getHeight());
            int dw=(int)Math.ceil(image.getWidth()*scale),dh=(int)Math.ceil(image.getHeight()*scale);
            int dx=(w-dw)/2,dy=(h-dh)/2;
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(image,dx,dy,dw,dh,null);
        }
    }
    private static BufferedImage load(String resource){
        try(InputStream stream=DiscoveryHomePanel.class.getResourceAsStream(resource)){
            if(stream!=null) return ImageIO.read(stream);
        }catch(Exception ignored){ /* Check the source-tree fallback below. */ }
        // Useful when running a one-file javac preview without copying resources.
        try {
            Path source=Path.of("src/main/resources"+resource);
            if(Files.isRegularFile(source)) return ImageIO.read(source.toFile());
        }catch(Exception ignored){ /* Gracefully render the gradient fallback. */ }
        return null;
    }
    private static Color blend(Color a,Color b,double t){
        return new Color((int)(a.getRed()*(1-t)+b.getRed()*t),
                (int)(a.getGreen()*(1-t)+b.getGreen()*t),
                (int)(a.getBlue()*(1-t)+b.getBlue()*t));
    }
}
