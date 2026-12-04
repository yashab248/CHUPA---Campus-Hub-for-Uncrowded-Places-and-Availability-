package ca.ubc.chupa.view;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.awt.*;
import java.awt.event.*;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * A native Swing implementation of the expanded CHUPA campus-discovery screens.
 * The source of truth is the same Java HTTP server as the existing Swing app.
 * No hardcoded study spaces, ratings, access eligibility or crowd measurements.
 */
public final class CampusGuidePanel extends JPanel {
    private static final Color NAVY = new Color(0x101D2D);
    private static final Color TEXT = new Color(0x19312E);
    private static final Color MUTED = new Color(0x61736D);
    private static final Color MINT = new Color(0xCFF5E3);
    private static final Color TEAL = new Color(0x097B61);
    private static final Color BG = new Color(0xF3F7F5);
    private static final Color LINE = new Color(0xDDE8E2);
    private static final ObjectMapper JSON = new ObjectMapper();

    private final HttpClient http = HttpClient.newHttpClient();
    private String base = "http://localhost:8080";
    private final List<JsonNode> spaces = new ArrayList<>();
    private final List<JsonNode> foods = new ArrayList<>();
    private JsonNode busyness;
    private JsonNode ratings;
    private final JTextField search = new JTextField();
    private final JComboBox<String> major = new JComboBox<>(new String[]{"All majors", "Engineering", "Computer Science", "Science", "Arts", "Commerce", "Law", "Medicine", "Forestry", "Education"});
    private final JComboBox<String> category = new JComboBox<>(new String[]{"All places", "Library", "Study lounge", "Building", "Residence", "Cafe"});
    private final JComboBox<String> crowd = new JComboBox<>(new String[]{"Any crowding", "Low", "Moderate", "High"});
    private final JComboBox<String> hour = new JComboBox<>(new String[]{"8 AM", "10 AM", "12 PM", "2 PM", "4 PM", "6 PM", "8 PM", "10 PM"});
    private final JCheckBox finals = new JCheckBox("Finals-week estimate");
    private final JLabel count = new JLabel("Connecting to CHUPA server...");
    private final JPanel cards = new JPanel();
    private final JPanel foodCards = new JPanel();
    private final JPanel foodRoot = new JPanel(new BorderLayout());
    private final JLabel foodCount = new JLabel("Loading food directory...");
    private final javax.swing.Timer filterTimer;
    private boolean fetching;

    public CampusGuidePanel() {
        setLayout(new BorderLayout()); setBackground(BG);
        JPanel basePanel = new JPanel(new BorderLayout()); basePanel.setBackground(BG);
        basePanel.setBorder(BorderFactory.createEmptyBorder(26, 45, 38, 45));
        basePanel.add(intro("THE CAMPUS, UNLOCKED", "Find your next favourite place.",
                "Explore the full campus directory, personalized by what matters to you."), BorderLayout.NORTH);

        JPanel center = new JPanel(); center.setOpaque(false); center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));
        JPanel bar = new JPanel(new GridLayout(2, 1, 0, 12)); bar.setOpaque(false);
        JPanel searchRow = new JPanel(new BorderLayout(12, 0)); searchRow.setOpaque(false);
        search.setFont(font(15, false)); search.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LINE), BorderFactory.createEmptyBorder(12, 16, 12, 16)));
        search.putClientProperty("JTextField.placeholderText", "Search UBC spaces, buildings, and study areas");
        searchRow.add(search, BorderLayout.CENTER);
        JButton refresh = pill("Refresh from server", true); refresh.addActionListener(e -> load());
        searchRow.add(refresh, BorderLayout.EAST); bar.add(searchRow);
        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0)); filters.setOpaque(false);
        for (JComboBox<String> c : List.of(major, category, crowd, hour)) {
            c.setFont(font(13, false)); c.setBackground(Color.WHITE); c.setPreferredSize(new Dimension(c == major ? 165 : 145, 39));
            c.addActionListener(e -> { if (c == hour) fetchBusyness(); else render(); });
            filters.add(c);
        }
        hour.setSelectedIndex(3);
        finals.setBackground(BG); finals.setForeground(TEXT); finals.addActionListener(e -> fetchBusyness());
        filters.add(finals); bar.add(filters);
        center.add(bar); center.add(Box.createVerticalStrut(18));
        count.setFont(font(13, true)); count.setForeground(MUTED); count.setAlignmentX(LEFT_ALIGNMENT);
        center.add(count); center.add(Box.createVerticalStrut(16));
        cards.setLayout(new GridLayout(0, 3, 16, 18)); cards.setOpaque(false);
        cards.setAlignmentX(LEFT_ALIGNMENT);
        center.add(cards); center.add(Box.createVerticalStrut(24));
        JLabel warning = new JLabel("Crowding is a modelled estimate, not live Google Maps occupancy. Access must be verified with UBC.");
        warning.setFont(font(12,false)); warning.setForeground(MUTED); warning.setAlignmentX(LEFT_ALIGNMENT);center.add(warning);
        basePanel.add(center, BorderLayout.CENTER);
        JScrollPane scroll = new JScrollPane(basePanel);scroll.setBorder(null);scroll.getVerticalScrollBar().setUnitIncrement(22);
        add(scroll, BorderLayout.CENTER);

        foodRoot.setBackground(BG); foodRoot.setBorder(BorderFactory.createEmptyBorder(28,45,35,45));
        foodRoot.add(intro("THE GOOD STUFF", "Coffee, snacks, and study breaks.",
                "Browse food near campus study areas. Check business hours before visiting."),BorderLayout.NORTH);
        JPanel foodBody = new JPanel();foodBody.setLayout(new BoxLayout(foodBody,BoxLayout.Y_AXIS));foodBody.setOpaque(false);
        foodCount.setForeground(MUTED);foodCount.setFont(font(13,true));
        JPanel foodBar = new JPanel(new BorderLayout());foodBar.setOpaque(false);foodBar.add(foodCount,BorderLayout.WEST);
        JButton suggest = pill("Suggest a vending machine +",true);
        suggest.addActionListener(e->suggestVending());foodBar.add(suggest,BorderLayout.EAST);
        foodBody.add(foodBar);foodBody.add(Box.createVerticalStrut(18));
        foodCards.setOpaque(false);foodCards.setLayout(new GridLayout(0,3,16,18));foodBody.add(foodCards);
        foodRoot.add(foodBody,BorderLayout.CENTER);
        filterTimer = new javax.swing.Timer(220,e->render());filterTimer.setRepeats(false);
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e){filterTimer.restart();}
            public void removeUpdate(DocumentEvent e){filterTimer.restart();}
            public void changedUpdate(DocumentEvent e){filterTimer.restart();}
        });
    }

    /** The food tab is a separate Swing component sharing this panel's server data. */
    public JComponent foodPage() {
        JScrollPane scroll = new JScrollPane(foodRoot);scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(22);return scroll;
    }

    public void connect(String serverUrl) {
        base = serverUrl.replaceAll("/+$", "");
        load();
    }

    private void load() {
        if (fetching) return;
        fetching = true;count.setText("SYNCING CAMPUS DIRECTORY...");
        new SwingWorker<JsonNode[],Void>() {
            @Override protected JsonNode[] doInBackground() throws Exception {
                return new JsonNode[]{CampusGuidePanel.this.get("/api/catalog"), CampusGuidePanel.this.get("/api/web/ratings"), CampusGuidePanel.this.get("/api/web/vending")};
            }
            @Override protected void done() {
                fetching = false;
                try {
                    JsonNode[] response = get();
                    spaces.clear();foods.clear();
                    if (response[0].isArray()) for (JsonNode n:response[0]) {
                        spaces.add(n);
                        if ("CAFE".equalsIgnoreCase(n.path("category").asText()) ||
                            "COFFEE".equalsIgnoreCase(n.path("category").asText())) foods.add(n);
                    }
                    ratings=response[1];render();renderFood(response[2]);fetchBusyness();
                } catch (Exception ex) {
                    count.setText("Could not load campus guide. Run ServerMain first, then refresh. " + reason(ex));
                }
            }
        }.execute();
    }
    private JsonNode get(String route) throws Exception {
        HttpResponse<String> response=http.send(HttpRequest.newBuilder(URI.create(base+route)).GET().build(),HttpResponse.BodyHandlers.ofString());
        if(response.statusCode()!=200)throw new IllegalStateException("HTTP "+response.statusCode()+" for "+route);
        return JSON.readTree(response.body());
    }
    private JsonNode post(String route, String json) throws Exception {
        HttpResponse<String> response=http.send(HttpRequest.newBuilder(URI.create(base+route))
                .header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(json)).build(),HttpResponse.BodyHandlers.ofString());
        if(response.statusCode()<200||response.statusCode()>=300)throw new IllegalStateException("Server rejected request (HTTP "+response.statusCode()+")");
        return JSON.readTree(response.body());
    }
    private void fetchBusyness() {
        if(spaces.isEmpty())return;
        int selected = 8+hour.getSelectedIndex()*2;
        boolean exam = finals.isSelected();
        new SwingWorker<JsonNode,Void>() {
            @Override protected JsonNode doInBackground() throws Exception {
                return CampusGuidePanel.this.get("/api/web/busyness?hour="+selected+"&finals="+exam);
            }
            @Override protected void done() {try {busyness=get();render();}catch(Exception ex){busyness=null;render();}}
        }.execute();
    }
    private void render() {
        cards.removeAll();
        String query=search.getText().trim().toLowerCase(Locale.ROOT);
        String cat=String.valueOf(category.getSelectedItem()).toUpperCase(Locale.ROOT);
        String busy=String.valueOf(crowd.getSelectedItem()).toUpperCase(Locale.ROOT);
        String mj=String.valueOf(major.getSelectedItem());
        List<JsonNode> chosen=new ArrayList<>();
        for(JsonNode n:spaces) {
            String name=n.path("name").asText("");String building=n.path("building").asText("");
            if(!query.isEmpty() && !(name+" "+building+" "+n.path("buildingCode").asText(""))
                    .toLowerCase(Locale.ROOT).contains(query)) continue;
            if(!cat.equals("ALL PLACES") && !n.path("category").asText("").toUpperCase(Locale.ROOT).contains(cat.replace("STUDY LOUNGE","LOUNGE"))) continue;
            if(!busy.equals("ANY CROWDING") && !n.path("crowding").asText("").equalsIgnoreCase(busy))continue;
            // A major is a preference/highlight, never a claim of authorized access.
            if(!mj.equals("All majors") && n.path("audience").isArray() && n.path("audience").size()>0) {
                boolean matches=false;String code=mj.toUpperCase(Locale.ROOT).replace(' ','_');
                for(JsonNode a:n.path("audience"))if(a.asText().contains(code))matches=true;
                if(!matches)continue;
            }
            chosen.add(n);
        }
        count.setText(chosen.size()+" STUDY SPACES  /  "+spaces.size()+" IN CHUPA DATABASE");
        if(chosen.isEmpty())cards.add(empty("Nothing matches those filters", "Try a different major or category."));
        else for(JsonNode n:chosen)cards.add(spaceCard(n));
        int rest=chosen.size()%3;if(rest!=0)for(int i=rest;i<3;i++){JPanel spacer=new JPanel();spacer.setOpaque(false);cards.add(spacer);}
        cards.revalidate();cards.repaint();
    }
    private JComponent spaceCard(JsonNode n) {
        JPanel card=new JPanel(new BorderLayout());card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE),BorderFactory.createEmptyBorder(17,19,17,19)));
        JPanel top=new JPanel(new BorderLayout());top.setOpaque(false);
        JLabel tag=label(n.path("category").asText("CAMPUS SPACE").replace('_',' '),11,true,TEAL);top.add(tag,BorderLayout.WEST);
        String access=n.path("accessPolicy").asText("UNKNOWN");
        top.add(label((access.equals("PUBLIC")||access.equals("OPEN"))?"OPEN":access.equals("UBC_COMMUNITY")?"UBC COMMUNITY":"CHECK ACCESS",10,true,MUTED),BorderLayout.EAST);
        card.add(top,BorderLayout.NORTH);
        JPanel body=new JPanel();body.setOpaque(false);body.setLayout(new BoxLayout(body,BoxLayout.Y_AXIS));
        body.add(Box.createVerticalStrut(12));
        Artwork artwork = new Artwork(n.path("category").asText("STUDY_SPACE"));
        artwork.setPreferredSize(new Dimension(320,116));
        artwork.setMaximumSize(new Dimension(1200,116));
        artwork.setAlignmentX(LEFT_ALIGNMENT);
        body.add(artwork);
        body.add(Box.createVerticalStrut(14));
        JLabel name=label(html(n.path("name").asText()),18,true,TEXT);
        name.setAlignmentX(LEFT_ALIGNMENT);body.add(name);body.add(Box.createVerticalStrut(7));
        JLabel loc=label(n.path("building").asText("UBC Vancouver"),12,false,MUTED);loc.setAlignmentX(LEFT_ALIGNMENT);
        body.add(loc);body.add(Box.createVerticalStrut(18));
        int pct=busyness==null?-1:busyness.path("spaces").path(n.path("id").asText()).path("percent").asInt(-1);
        JLabel busy=label(pct<0?"Crowding estimate unavailable":"Estimated busyness   "+pct+"%",12,true,pct>74?new Color(0xB35B3E):TEAL);
        busy.setAlignmentX(LEFT_ALIGNMENT);body.add(busy);body.add(Box.createVerticalStrut(7));
        JProgressBar meter=new JProgressBar(0,100);meter.setValue(Math.max(pct,0));meter.setPreferredSize(new Dimension(100,9));meter.setMaximumSize(new Dimension(1000,9));
        meter.setForeground(pct>74?new Color(0xE19264):TEAL);meter.setBackground(new Color(0xEAF0EC));meter.setBorderPainted(false);
        body.add(meter);body.add(Box.createVerticalStrut(16));
        JPanel tags=new JPanel(new FlowLayout(FlowLayout.LEFT,7,0));tags.setOpaque(false);
        if(n.path("chargingOutlets").asBoolean())tags.add(chip("Outlets"));
        if(n.path("groupStudy").asBoolean())tags.add(chip("Group study"));
        if(n.path("individualStudy").asBoolean())tags.add(chip("Solo"));
        body.add(tags);body.add(Box.createVerticalStrut(14));
        JsonNode rating=ratings==null?null:ratings.path(n.path("id").asText());
        body.add(label(rating!=null&&rating.has("average")?"★ "+rating.path("average").asText()+"  ·  "+rating.path("count").asText()+" ratings":"Community ratings welcome",12,false,MUTED));
        card.add(body,BorderLayout.CENTER);
        JButton open=pill("Explore this space  →",true);
        open.addActionListener(e->details(n));card.add(open,BorderLayout.SOUTH);
        return card;
    }
    /** Lightweight illustrated category artwork; genuine photos remain optional in the original Explore tab. */
    private static final class Artwork extends JPanel {
        private final String kind;
        Artwork(String kind){this.kind=kind;setOpaque(false);}
        @Override protected void paintComponent(Graphics original){
            Graphics2D g=(Graphics2D)original.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            int w=getWidth(),h=getHeight();
            boolean cafe=kind.contains("CAFE"), library=kind.contains("LIBRARY"), residence=kind.contains("RESIDENCE");
            Color a=cafe?new Color(0xEDE5D5):library?new Color(0xD8EBDF):residence?new Color(0xE4E6F0):new Color(0xDEEBE8);
            Color b=cafe?new Color(0xBDA88F):library?new Color(0xA1C5B6):residence?new Color(0xB1BED5):new Color(0xAFCFC4);
            g.setPaint(new GradientPaint(0,0,a,w,h,b));g.fillRoundRect(0,0,w,h,18,18);
            g.setColor(new Color(255,255,255,75));g.fillOval(w-115,-55,195,195);
            g.setColor(new Color(255,255,255,65));g.fillOval(-70,58,150,150);
            g.setColor(new Color(0x476D65));
            g.setStroke(new BasicStroke(5,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            if(cafe){
                g.drawRoundRect(w/2-41,43,73,45,10,10);g.drawArc(w/2+23,48,34,28,275,260);
                g.drawLine(w/2-48,90,w/2+45,90);
            }else if(library){
                for(int i=0;i<5;i++){g.fillRoundRect(w/2-58+i*26,32,18,61,3,3);}
                g.fillRoundRect(w/2-66,96,145,6,3,3);
            }else{
                g.drawRoundRect(w/2-53,38,107,62,8,8);
                g.drawLine(w/2-62,100,w/2+63,100);
                for(int i=0;i<3;i++)for(int j=0;j<2;j++)g.fillRoundRect(w/2-37+i*29,48+j*23,13,14,3,3);
            }
            g.dispose();
        }
    }

    private void details(JsonNode n) {
        String id=n.path("id").asText();String name=n.path("name").asText();
        JDialog dlg=new JDialog((Frame)SwingUtilities.getWindowAncestor(this),name,true);
        dlg.setSize(650,570);dlg.setLocationRelativeTo(this);
        JPanel panel=new JPanel();panel.setBackground(BG);panel.setLayout(new BoxLayout(panel,BoxLayout.Y_AXIS));
        panel.setBorder(BorderFactory.createEmptyBorder(26,32,25,32));
        panel.add(label("CAMPUS SPOTLIGHT  /  "+n.path("buildingCode").asText("UBC"),12,true,TEAL));
        panel.add(Box.createVerticalStrut(12));panel.add(label(html(name),25,true,TEXT));
        panel.add(Box.createVerticalStrut(8));panel.add(label(n.path("building").asText("UBC"),14,false,MUTED));
        panel.add(Box.createVerticalStrut(20));
        panel.add(detailLine("Access guidance",n.path("accessPolicy").asText("Not specified").replace('_',' ')));
        panel.add(detailLine("Noise",n.path("noiseLevel").asText("Unknown")));
        panel.add(detailLine("Crowding label",n.path("crowding").asText("Unknown")));
        JsonNode estimated=busyness==null?null:busyness.path("spaces").path(id);
        panel.add(detailLine("Estimated busyness",estimated!=null&&estimated.has("percent")?estimated.path("percent").asText()+"%  (modelled)":"Unavailable"));
        panel.add(detailLine("Access notes",n.path("accessNotes").asText("Verify eligibility and opening hours with UBC.")));
        panel.add(detailLine("On-site food",join(n.path("onSiteFood"))));
        panel.add(detailLine("Nearby food",nearby(n.path("nearbyFood"))));
        panel.add(Box.createVerticalStrut(19));
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.LEFT,9,0));actions.setOpaque(false);
        JButton maps=pill("Directions ↗",true);maps.addActionListener(e->openMaps(name+" UBC Vancouver"));actions.add(maps);
        JButton rate=pill("Rate this spot ★",false);rate.addActionListener(e->{submitRating(id);dlg.dispose();});actions.add(rate);
        JButton close=pill("Close",false);close.addActionListener(e->dlg.dispose());actions.add(close);
        panel.add(actions);panel.add(Box.createVerticalStrut(16));
        panel.add(label("Crowding estimates are not live seat counts. Access is not verified.",11,false,MUTED));
        JScrollPane scroll=new JScrollPane(panel);scroll.setBorder(null);scroll.getVerticalScrollBar().setUnitIncrement(15);
        dlg.add(scroll);dlg.setVisible(true);
    }
    private void submitRating(String id) {
        Object value=JOptionPane.showInputDialog(this,"How would you rate this study spot?", "Community rating",
                JOptionPane.QUESTION_MESSAGE,null,new String[]{"5 — Excellent","4 — Great","3 — Okay","2 — Not great","1 — Poor"},"5 — Excellent");
        if(value==null)return;
        int score=Integer.parseInt(value.toString().substring(0,1));
        new SwingWorker<JsonNode,Void>() {
            @Override protected JsonNode doInBackground() throws Exception {return post("/api/web/ratings","{\"spotId\":"+JSON.writeValueAsString(id)+",\"rating\":"+score+"}");}
            @Override protected void done(){try{get();JOptionPane.showMessageDialog(CampusGuidePanel.this,"Rating saved on the CHUPA server.");reloadRatings();}catch(Exception ex){JOptionPane.showMessageDialog(CampusGuidePanel.this,"Rating not saved: "+reason(ex));}}
        }.execute();
    }
    private void reloadRatings() {
        new SwingWorker<JsonNode,Void>(){
            @Override protected JsonNode doInBackground() throws Exception{return CampusGuidePanel.this.get("/api/web/ratings");}
            @Override protected void done(){try{ratings=get();render();}catch(Exception ignored){}}
        }.execute();
    }
    private void renderFood(JsonNode suggestions) {
        foodCards.removeAll();
        List<JsonNode> entries=new ArrayList<>(foods);
        // The rich dataset also provides nearby-food references; these are display-only research pointers.
        Map<String,String> names=new LinkedHashMap<>();
        for(JsonNode place:spaces)for(JsonNode f:place.path("nearbyFood")){
            String key=f.path("id").asText(f.path("name").asText());
            names.putIfAbsent(key,f.path("name").asText("Campus cafe"));
        }
        for(JsonNode food:entries)names.remove(food.path("id").asText());
        foodCount.setText((entries.size()+names.size())+" CAMPUS FOOD SUGGESTIONS");
        for(JsonNode n:entries)foodCards.add(foodCard(n.path("name").asText(),n.path("building").asText("UBC"),true));
        for(String name:names.values())foodCards.add(foodCard(name,"Near campus study areas",false));
        int size=entries.size()+names.size();if(size%3!=0)for(int i=size%3;i<3;i++){JPanel blank=new JPanel();blank.setOpaque(false);foodCards.add(blank);}
        foodCards.revalidate();foodCards.repaint();
    }
    private JComponent foodCard(String name,String location,boolean verifiedRecord){
        JPanel p=new JPanel(new BorderLayout(0,10));p.setBackground(Color.WHITE);
        p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE),BorderFactory.createEmptyBorder(20,19,19,19)));
        JPanel info=new JPanel();info.setOpaque(false);info.setLayout(new BoxLayout(info,BoxLayout.Y_AXIS));
        info.add(label("COFFEE & CAMPUS BITES",11,true,TEAL));info.add(Box.createVerticalStrut(14));
        info.add(label(html(name),18,true,TEXT));info.add(Box.createVerticalStrut(10));
        info.add(label(location,12,false,MUTED));info.add(Box.createVerticalStrut(10));
        info.add(label(verifiedRecord?"In CHUPA catalog":"Nearby food research suggestion",11,false,MUTED));
        p.add(info,BorderLayout.CENTER);
        JButton open=pill("View on Google Maps  ↗",true);open.addActionListener(e->openMaps(name+" Vancouver UBC"));p.add(open,BorderLayout.SOUTH);
        return p;
    }
    private void suggestVending(){
        JTextField place=new JTextField(),items=new JTextField();
        JPanel form=new JPanel(new GridLayout(4,1,0,5));form.add(new JLabel("Vending machine location:"));form.add(place);
        form.add(new JLabel("What does it sell (optional)?"));form.add(items);
        if(JOptionPane.showConfirmDialog(this,form,"Suggest a vending machine",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;
        if(place.getText().isBlank()){JOptionPane.showMessageDialog(this,"Enter a location.");return;}
        new SwingWorker<JsonNode,Void>(){
            @Override protected JsonNode doInBackground() throws Exception {
                return post("/api/web/vending","{\"place\":"+JSON.writeValueAsString(place.getText())+",\"items\":"+JSON.writeValueAsString(items.getText())+"}");
            }
            @Override protected void done(){try{get();JOptionPane.showMessageDialog(CampusGuidePanel.this,"Suggestion saved on the server.");}catch(Exception ex){JOptionPane.showMessageDialog(CampusGuidePanel.this,"Could not save: "+reason(ex));}}
        }.execute();
    }
    private void openMaps(String query) {
        try{Desktop.getDesktop().browse(URI.create("https://www.google.com/maps/search/?api=1&query="+
                URLEncoder.encode(query,StandardCharsets.UTF_8)));}
        catch(Exception ex){JOptionPane.showMessageDialog(this,"Unable to open maps: "+reason(ex));}
    }
    private static JPanel intro(String kicker,String title,String sub){
        JPanel p=new JPanel();p.setOpaque(false);p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));
        p.add(label(kicker,11,true,TEAL));p.add(Box.createVerticalStrut(10));
        p.add(label(title,31,true,TEXT));p.add(Box.createVerticalStrut(9));p.add(label(sub,14,false,MUTED));
        p.add(Box.createVerticalStrut(25));return p;
    }
    private static JPanel empty(String heading,String detail){
        JPanel p=new JPanel();p.setBackground(Color.WHITE);p.setBorder(BorderFactory.createEmptyBorder(34,20,34,20));
        p.setLayout(new GridLayout(2,1));p.add(label(heading,17,true,TEXT));p.add(label(detail,13,false,MUTED));return p;
    }
    private static JComponent detailLine(String key,String val){
        JPanel p=new JPanel(new BorderLayout(12,0));p.setMaximumSize(new Dimension(1000,53));p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(8,0,8,0));
        p.add(label(key,12,true,TEAL),BorderLayout.WEST);JLabel text=label(html(val),12,false,TEXT);
        p.add(text,BorderLayout.CENTER);return p;
    }
    private static String join(JsonNode a){
        if(!a.isArray()||a.isEmpty())return "Not listed";
        List<String> names=new ArrayList<>();for(JsonNode item:a)names.add(item.asText());return String.join(", ",names);
    }
    private static String nearby(JsonNode a){
        if(!a.isArray()||a.isEmpty())return "Not listed";
        List<String> names=new ArrayList<>();for(JsonNode item:a)names.add(item.path("name").asText()+
                (item.has("walkMinutes")?" ("+item.path("walkMinutes").asText()+" min walk)":""));
        return String.join(", ",names);
    }
    private static JButton pill(String text,boolean accent){
        JButton b=new JButton(text);b.setFont(font(13,true));b.setBackground(accent?TEAL:MINT);
        b.setForeground(accent?Color.WHITE:TEXT);b.setFocusPainted(false);
        b.setBorder(BorderFactory.createEmptyBorder(12,17,12,17));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));return b;
    }
    private static JLabel chip(String text){
        JLabel l=label(text,11,true,TEAL);l.setOpaque(true);l.setBackground(MINT);
        l.setBorder(BorderFactory.createEmptyBorder(5,8,5,8));return l;
    }
    private static JLabel label(String text,int size,boolean bold,Color color){
        JLabel l=new JLabel(text);l.setFont(font(size,bold));l.setForeground(color);return l;
    }
    private static Font font(int size,boolean bold){return new Font("Segoe UI",bold?Font.BOLD:Font.PLAIN,size);}
    private static String html(String s){return "<html><body style='width:230px'>"+s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")+"</body></html>";}
    private static String reason(Throwable e){Throwable t=e.getCause()==null?e:e.getCause();return t.getMessage()==null?t.toString():t.getMessage();}
}
