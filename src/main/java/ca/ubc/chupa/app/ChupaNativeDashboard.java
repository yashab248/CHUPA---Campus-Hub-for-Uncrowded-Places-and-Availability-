package ca.ubc.chupa.app;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalTime;
import java.util.*;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * Native Swing implementation of CHUPA's campus explorer interface.
 * All catalog, ranking, crowding and rating information is read from the Java server.
 * It does not invoke a browser or invent rankings in frontend code.
 */
final class ChupaNativeDashboard {
    private static final Color BG = new Color(12, 25, 25);
    private static final Color SURFACE = new Color(20, 37, 37);
    private static final Color PANEL = new Color(29, 48, 47);
    private static final Color MINT = new Color(175, 244, 199);
    private static final Color LIGHT = new Color(237, 246, 239);
    private static final Color FADED = new Color(160, 181, 176);
    private static final Color LINE = new Color(55, 75, 71);
    private final JFrame frame = new JFrame("CHUPA  |  Campus Explorer");
    private final CardLayout pages = new CardLayout();
    private final JPanel deck = new JPanel(pages);
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
    private final ObjectMapper json = new ObjectMapper();
    private final String base;
    private final JTextField query = new JTextField();
    private final JComboBox<String> kind = new JComboBox<>(new String[]{"All study spaces", "Individual study", "Group study", "Charging outlets", "Libraries", "Residences"});
    private final JComboBox<String> major = new JComboBox<>(new String[]{"All majors", "Engineering", "Computer Science", "Science", "Arts", "Commerce / Sauder", "Kinesiology", "Medicine / Health", "Forestry", "Education", "Law"});
    private final JComboBox<String> year = new JComboBox<>(new String[]{"Any year", "First year", "Second year", "Third year", "Fourth year", "Graduate"});
    private final JComboBox<String> residence = new JComboBox<>(new String[]{"Not living in residence", "Totem Park", "Place Vanier", "Orchard Commons", "Walter Gage", "Ponderosa Commons", "Brock Commons", "Marine Drive", "Exchange"});
    private final JComboBox<String> mode = new JComboBox<>(new String[]{"Individual", "Group", "Either"});
    private final JComboBox<String> noise = new JComboBox<>(new String[]{"Quiet", "Moderate", "Lively"});
    private final JComboBox<String> priority = new JComboBox<>(new String[]{"Quiet environment", "Lower crowding", "Amenities"});
    private final JCheckBox power = new JCheckBox("Charging outlets required");
    private final JCheckBox finals = new JCheckBox("Finals-week estimate (+crowding)");
    private final JLabel connectivity = new JLabel("CONNECTING TO SERVER");
    private final JLabel total = new JLabel("Loading study spaces…");
    private final JPanel exploreGrid = new JPanel(new GridLayout(0, 3, 16, 16));
    private final JPanel matchGrid = new JPanel(new GridLayout(0, 3, 16, 16));
    private final JPanel foodGrid = new JPanel(new GridLayout(0, 3, 16, 16));
    private final LinkedHashMap<String, JsonNode> catalog = new LinkedHashMap<>();
    private final Map<String, Integer> crowdValues = new HashMap<>();
    private final Map<String, JsonNode> ratingValues = new HashMap<>();
    private final Map<String, String> liked = new HashMap<>();
    private final JLabel matchStatus = new JLabel("Set your preferences, then generate your matches.");
    private final JLabel foodStatus = new JLabel("Food & coffee near campus study areas");
    private final JPanel home = new JPanel(new BorderLayout());
    private JPanel nav;
    private final javax.swing.Timer searchDebounce;
    private BufferedImage lamp;

    ChupaNativeDashboard(String server) {
        base = server.replaceAll("/+$", "");
        try (InputStream in = getClass().getResourceAsStream("/chupa/hero/study-lamp-on.jpg")) {
            if (in != null) lamp = ImageIO.read(in);
        } catch (IOException ignored) { }
        searchDebounce = new javax.swing.Timer(180, e -> renderExplore());
        searchDebounce.setRepeats(false);
    }

    void showWindow() {
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setMinimumSize(new Dimension(1030, 720));
        frame.setSize(1450, 920);
        frame.setLocationRelativeTo(null);
        frame.getContentPane().setBackground(BG);
        frame.setLayout(new BorderLayout());
        frame.add(header(), BorderLayout.NORTH);
        deck.setBackground(BG);
        buildHome();
        deck.add(home, "home");
        deck.add(explorePage(), "explore");
        deck.add(matchesPage(), "matches");
        deck.add(foodPage(), "food");
        frame.add(deck, BorderLayout.CENTER);
        frame.setVisible(true);
        page("home");
        query.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { searchDebounce.restart(); }
            public void removeUpdate(DocumentEvent e) { searchDebounce.restart(); }
            public void changedUpdate(DocumentEvent e) { searchDebounce.restart(); }
        });
        kind.addActionListener(e -> renderExplore());
        finals.addActionListener(e -> refreshForecast());
        loadInitialData();
    }

    private JPanel header() {
        JPanel top = new JPanel(new BorderLayout(30, 0));
        top.setBackground(BG);
        top.setBorder(new EmptyBorder(19, 36, 19, 36));
        JLabel logo = txt("◉  CHUPA", 24, Font.BOLD, MINT);
        top.add(logo, BorderLayout.WEST);
        nav = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0)); nav.setOpaque(false);
        for (String[] pair : new String[][]{{"Home", "home"}, {"Explore", "explore"}, {"Find my spot", "matches"}, {"Food & coffee", "food"}}) {
            JButton b = button(pair[0], false); b.addActionListener(e -> page(pair[1])); nav.add(b);
        }
        top.add(nav, BorderLayout.CENTER);
        connectivity.setFont(new Font("SansSerif", Font.BOLD, 11)); connectivity.setForeground(FADED);
        top.add(connectivity, BorderLayout.EAST);
        return top;
    }

    private void page(String name) {
        pages.show(deck, name);
        if ("explore".equals(name)) renderExplore();
    }

    private void buildHome() {
        home.setBackground(BG);
        JPanel hero = new JPanel(new GridLayout(1, 2, 14, 0)); hero.setBackground(BG);
        hero.setBorder(new EmptyBorder(50, 62, 62, 62));
        JPanel copy = vertical(26);
        copy.add(txt("YOUR CAMPUS. YOUR CORNER.", 13, Font.BOLD, MINT));
        JLabel headline = html("Find your<br>focus <font color='#AFF4C7'>somewhere<br>better.</font>", 54, LIGHT);
        copy.add(headline);
        copy.add(html("Discover study spaces designed for how you work.<br>Explore campus, find your match, and make your time count.", 16, FADED));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0)); actions.setOpaque(false);
        JButton find = button("Find my spot  →", true); find.addActionListener(e -> page("matches"));
        JButton browse = button("Explore campus", false); browse.addActionListener(e -> page("explore"));
        actions.add(find); actions.add(browse); copy.add(actions);
        copy.add(txt("CURATED CAMPUS SPACES   •   UBC VANCOUVER   •   LOCAL COMMUNITY DATA", 11, Font.BOLD, FADED));
        hero.add(copy);
        JPanel picture = new JPanel() {
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D gg = (Graphics2D) g.create();
                gg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                int w=getWidth(), h=getHeight();
                gg.setColor(SURFACE); gg.fillRoundRect(0,0,w,h,25,25);
                if (lamp!=null) {
                    double s=Math.max((double)w/lamp.getWidth(), (double)h/lamp.getHeight());
                    int iw=(int)(lamp.getWidth()*s), ih=(int)(lamp.getHeight()*s);
                    gg.setClip(new java.awt.geom.RoundRectangle2D.Double(0,0,w,h,25,25));
                    gg.drawImage(lamp,(w-iw)/2,(h-ih)/2,iw,ih,null);
                }
                gg.dispose();
            }
        };
        picture.setOpaque(false);
        hero.add(picture);
        home.add(hero, BorderLayout.CENTER);
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.CENTER, 42, 10)); bottom.setBackground(SURFACE);
        bottom.add(txt("PERSONALIZED RECOMMENDATIONS", 11, Font.BOLD, MINT));
        bottom.add(txt("REAL JAVA BACKEND", 11, Font.BOLD, MINT));
        bottom.add(txt("STUDY • SNACK • REPEAT", 11, Font.BOLD, MINT));
        home.add(bottom,BorderLayout.SOUTH);
    }

    private JPanel explorePage() {
        JPanel outer = vertical(22);
        JPanel intro = vertical(9);
        intro.add(txt("EXPLORE CAMPUS", 12, Font.BOLD, MINT));
        intro.add(txt("A spot for every study session.", 34, Font.BOLD, LIGHT));
        intro.add(txt("Find quiet corners, group tables, outlets and campus favorites.", 15, Font.PLAIN, FADED));
        outer.add(intro);
        JPanel controls = new JPanel(new BorderLayout(14,0)); controls.setOpaque(false);
        styleInput(query); query.setToolTipText("Search by study space or building");
        controls.add(query,BorderLayout.CENTER);
        styleCombo(kind); controls.add(kind,BorderLayout.EAST); outer.add(controls);
        JPanel sub = new JPanel(new BorderLayout()); sub.setOpaque(false); total.setForeground(MINT);
        total.setFont(new Font("SansSerif",Font.BOLD,13)); sub.add(total,BorderLayout.WEST);
        finals.setOpaque(false); finals.setForeground(LIGHT); sub.add(finals,BorderLayout.EAST); outer.add(sub);
        exploreGrid.setOpaque(false); outer.add(exploreGrid);
        return scroll(outer);
    }

    private JPanel matchesPage() {
        JPanel outer = vertical(20);
        outer.add(txt("FIND MY SPOT", 12, Font.BOLD, MINT));
        outer.add(txt("Made for how you study.", 34, Font.BOLD, LIGHT));
        outer.add(txt("These answers go to the Java recommendation engine — not a demo-only scoring function.",15,Font.PLAIN,FADED));
        JPanel form = new JPanel(new GridLayout(0, 2, 15, 12)); form.setOpaque(false);
        addField(form, "1  Your major / faculty", major);
        addField(form, "2  Your year of study", year);
        addField(form, "3  Your residence (optional)", residence);
        addField(form, "4  Study style", mode);
        addField(form, "5  Preferred noise level", noise);
        addField(form, "6  What matters most?", priority);
        JPanel p = vertical(9); p.add(txt("7  Essentials", 12, Font.BOLD, FADED));
        power.setOpaque(false); power.setForeground(LIGHT); p.add(power); form.add(p);
        JPanel actionWrap = vertical(9); actionWrap.add(txt("8  Recommendation results", 12, Font.BOLD, FADED));
        JButton generate=button("Find my matches  →",true); generate.addActionListener(e->loadMatches());
        actionWrap.add(generate);form.add(actionWrap);
        outer.add(form); matchStatus.setForeground(MINT); outer.add(matchStatus);
        matchGrid.setOpaque(false);outer.add(matchGrid);
        return scroll(outer);
    }

    private JPanel foodPage() {
        JPanel outer=vertical(20);
        outer.add(txt("CAMPUS FOOD GUIDE",12,Font.BOLD,MINT));
        outer.add(txt("A study break, sorted.",34,Font.BOLD,LIGHT));
        outer.add(txt("Find cafés and food-adjacent spaces in the real campus catalog.",15,Font.PLAIN,FADED));
        foodStatus.setForeground(MINT);outer.add(foodStatus);
        foodGrid.setOpaque(false);outer.add(foodGrid);
        JButton suggest=button("Suggest a vending machine",true);
        suggest.addActionListener(e->suggestVending());outer.add(suggest);
        return scroll(outer);
    }

    private void addField(JPanel form,String label,JComboBox<String> combo) {
        JPanel wrapper=vertical(7);
        wrapper.add(txt(label,12,Font.BOLD,FADED));styleCombo(combo);wrapper.add(combo);
        form.add(wrapper);
    }

    private void loadInitialData() {
        fetch("/api/catalog", node -> {
            if(!node.isArray()) throw new IllegalStateException("Expected catalog array");
            catalog.clear();
            for(JsonNode spot:node) if(spot.path("id").isTextual()) catalog.put(spot.path("id").asText(),spot);
            connectivity.setText("●  SERVER CONNECTED");connectivity.setForeground(MINT);
            renderExplore();renderFood();refreshForecast();fetch("/api/web/ratings", values -> {
                ratingValues.clear();values.fields().forEachRemaining(e->ratingValues.put(e.getKey(),e.getValue()));
            },err->{});
        },err->{connectivity.setText("●  SERVER OFFLINE");connectivity.setForeground(new Color(255,143,137));
            total.setText("Cannot connect to " + base + " — start ServerMain first.");});
    }

    private void renderExplore() {
        if(catalog.isEmpty()) return;
        List<JsonNode> selected=new ArrayList<>();
        String term=query.getText().trim().toLowerCase(Locale.ROOT), f=Objects.toString(kind.getSelectedItem(),"");
        for(JsonNode s:catalog.values()) {
            String hay=(s.path("name").asText()+" "+s.path("building").asText()).toLowerCase(Locale.ROOT);
            if(!hay.contains(term))continue;
            if("Individual study".equals(f)&&!s.path("individualStudy").asBoolean())continue;
            if("Group study".equals(f)&&!s.path("groupStudy").asBoolean())continue;
            if("Charging outlets".equals(f)&&!s.path("chargingOutlets").asBoolean())continue;
            if("Libraries".equals(f)&&!"LIBRARY".equals(s.path("category").asText()))continue;
            if("Residences".equals(f)&&!s.path("category").asText().contains("RESIDENCE"))continue;
            selected.add(s);
        }
        total.setText(selected.size()+" SPACES  ·  "+catalog.size()+" IN CAMPUS CATALOG");
        renderCards(exploreGrid,selected,null);
    }

    private void renderFood() {
        List<JsonNode> selected=new ArrayList<>();
        for(JsonNode s:catalog.values()) {
            String type=s.path("category").asText("").toUpperCase(Locale.ROOT);
            if(type.contains("CAFE")||type.contains("FOOD"))selected.add(s);
        }
        foodStatus.setText(selected.size()+" CAFÉS AND FOOD SPOTS · NEARBY FOOD LISTED IN STUDY SPACE DETAILS");
        renderCards(foodGrid,selected,null);
    }

    private void loadMatches() {
        if(catalog.isEmpty()){warn("Start the server and load the catalog before requesting recommendations.");return;}
        matchStatus.setText("Asking the Java backend to rank your matches…");
        String m = Objects.toString(mode.getSelectedItem(),"Individual").toLowerCase(Locale.ROOT);
        if(m.equals("either")) m="either";
        String n = Objects.toString(noise.getSelectedItem(),"Quiet").toUpperCase(Locale.ROOT);
        String pr = switch(priority.getSelectedIndex()){case 1->"lowcrowd";case 2->"amenities";default->"quiet";};
        String route="/api/web/recommendations?limit=18&mode="+enc(m)+"&noise="+enc(n)
                +"&power="+(power.isSelected()?"yes":"no")+"&priority="+enc(pr)
                +"&major="+enc(Objects.toString(major.getSelectedItem(),""))
                +"&year="+enc(Objects.toString(year.getSelectedItem(),""))
                +"&residence="+enc(Objects.toString(residence.getSelectedItem(),""));
        fetch(route, result -> {
            List<JsonNode> selected=new ArrayList<>();Map<String,Double> scores=new HashMap<>();
            for(JsonNode r:result){JsonNode s=catalog.get(r.path("id").asText());if(s!=null){selected.add(s);scores.put(s.path("id").asText(),r.path("score").asDouble());}}
            matchStatus.setText(selected.size()+" PERSONALIZED RESULTS  ·  BACKEND CALCULATED SCORES");
            renderCards(matchGrid,selected,scores);
        },err->matchStatus.setText("Unable to load recommendations: "+err));
    }

    private void renderCards(JPanel target,List<JsonNode> spaces,Map<String,Double> scores) {
        target.removeAll();
        if(spaces.isEmpty())target.add(txt("No matching results. Try changing your filters.",16,Font.PLAIN,FADED));
        for(JsonNode s:spaces)target.add(card(s,scores==null?null:scores.get(s.path("id").asText())));
        int remainder=spaces.size()%3; if(remainder>0)for(int i=remainder;i<3;i++){JPanel filler=new JPanel();filler.setOpaque(false);target.add(filler);}
        target.revalidate();target.repaint();
    }

    private JPanel card(JsonNode s,Double score) {
        JPanel block=new JPanel(new BorderLayout(0,13));block.setBackground(SURFACE);
        block.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE),new EmptyBorder(19,21,18,21)));
        JPanel heading=vertical(9);
        String type=s.path("category").asText("STUDY SPACE").replace('_',' ');
        heading.add(txt(type,10,Font.BOLD,MINT));
        JTextArea name=new JTextArea(s.path("name").asText("Study space"));name.setWrapStyleWord(true);name.setLineWrap(true);
        name.setEditable(false);name.setFocusable(false);name.setFont(new Font("SansSerif",Font.BOLD,19));name.setForeground(LIGHT);
        name.setOpaque(false);name.setPreferredSize(new Dimension(220,55));heading.add(name);
        heading.add(txt(s.path("building").asText("UBC Vancouver"),12,Font.PLAIN,FADED));
        block.add(heading,BorderLayout.NORTH);
        JPanel meta=vertical(10);
        String crowd=s.path("crowding").asText("UNKNOWN");
        Integer pct=crowdValues.get(s.path("id").asText());
        meta.add(txt("◉ "+(pct!=null?pct+"% predicted busy":"Recorded: "+crowd)+"     "+(s.path("chargingOutlets").asBoolean()?"⚡ Outlets":""),12,Font.BOLD,MINT));
        if(score!=null)meta.add(txt(String.format(Locale.ROOT,"%.1f%% MATCH",score),19,Font.BOLD,MINT));
        String access=s.path("accessPolicy").asText("UBC_COMMUNITY").replace('_',' ');
        meta.add(txt("Access: "+access,11,Font.PLAIN,FADED));
        JButton details=button("View details  →",false);details.addActionListener(e->details(s));meta.add(details);
        block.add(meta,BorderLayout.SOUTH);
        block.setPreferredSize(new Dimension(250,230));
        return block;
    }

    private void details(JsonNode s) {
        String id=s.path("id").asText();
        JDialog dialog=new JDialog(frame,s.path("name").asText("Study details"),true);
        dialog.setSize(680,650);dialog.setLocationRelativeTo(frame);
        JPanel body=vertical(15);body.setBorder(new EmptyBorder(27,30,27,30));
        body.add(txt("CAMPUS SPOT DETAILS",12,Font.BOLD,MINT));
        body.add(html(escape(s.path("name").asText()),27,LIGHT));
        body.add(txt(s.path("building").asText(),16,Font.PLAIN,FADED));
        JPanel labels=new JPanel(new GridLayout(0,2,12,8));labels.setOpaque(false);
        for(String[] pair:new String[][]{{"Study type",(s.path("individualStudy").asBoolean()?"Individual ":"")+(s.path("groupStudy").asBoolean()?"Group":"")},{"Noise level",s.path("noiseLevel").asText("Unspecified")},{"Charging outlets",s.path("chargingOutlets").asBoolean()?"Yes":"Not listed"},{"Recorded crowding",s.path("crowding").asText("Unknown")},{"Access policy",s.path("accessPolicy").asText("Unverified")},{"Capacity",s.path("capacity").asText("Not measured")}}){labels.add(txt(pair[0],12,Font.PLAIN,FADED));labels.add(txt(pair[1],12,Font.BOLD,LIGHT));}
        body.add(labels);
        JsonNode food=s.path("nearbyFood");
        if(food.isArray()&&!food.isEmpty()){
            body.add(txt("NEARBY FOOD",12,Font.BOLD,MINT));
            for(JsonNode item:food){String name=item.path("name").asText("Food spot");String walk=item.has("walkMinutes")?" · ~"+item.path("walkMinutes").asInt()+" min walk":"";
                body.add(txt("• "+name+walk,13,Font.PLAIN,LIGHT));}
        }
        JsonNode hours=s.path("weeklyHours");
        if(hours.isObject()){
            String key=java.time.LocalDate.now().getDayOfWeek().name();JsonNode h=hours.path(key);
            body.add(txt("TODAY'S RECORDED HOURS",12,Font.BOLD,MINT));
            body.add(txt(h.path("closed").asBoolean()?"Closed today":h.path("opens").asText("?")+" – "+h.path("closes").asText("?"),13,Font.PLAIN,LIGHT));
        }
        JPanel ratingBar=new JPanel(new FlowLayout(FlowLayout.LEFT,8,0));ratingBar.setOpaque(false);
        ratingBar.add(txt("RATE THIS SPACE",12,Font.BOLD,MINT));
        for(int n=1;n<=5;n++){final int value=n;JButton star=button(n+" ★",false);star.addActionListener(e->submitRating(id,value));ratingBar.add(star);}body.add(ratingBar);
        JsonNode rating=ratingValues.get(id);
        if(rating!=null)body.add(txt("Community rating: "+rating.path("average").asText("-")+" / 5 ("+rating.path("count").asInt()+" ratings)",12,Font.PLAIN,FADED));
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.LEFT,10,0));actions.setOpaque(false);
        JButton map=button("Open in Google Maps ↗",true);map.addActionListener(e -> {
            try{Desktop.getDesktop().browse(URI.create("https://www.google.com/maps/search/?api=1&query="+enc(s.path("building").asText()+" UBC Vancouver")));}
            catch(Exception ex){warn("Unable to open maps: "+ex.getMessage());}
        });actions.add(map);
        JButton report=button("Report crowding",false);report.addActionListener(e->reportCrowding(id));actions.add(report);
        JButton upload=button("Upload study-space photo",false); upload.addActionListener(e->uploadPhoto(id)); actions.add(upload);
        body.add(actions);
        body.add(txt("Access is informational. Crowding is modelled, not live Google Maps data.",11,Font.ITALIC,FADED));
        JPanel scroll=scroll(body);dialog.add(scroll);dialog.setVisible(true);
    }


    private void uploadPhoto(String id) {
        JFileChooser picker=new JFileChooser();picker.setDialogTitle("Choose a study-space photo (JPEG or PNG)");
        if(picker.showOpenDialog(frame)!=JFileChooser.APPROVE_OPTION)return;
        try {
            BufferedImage original=ImageIO.read(picker.getSelectedFile());
            if(original==null){warn("That file is not a readable image.");return;}
            double scale=Math.min(1.0,1100.0/Math.max(original.getWidth(),original.getHeight()));
            int w=Math.max(1,(int)(original.getWidth()*scale));
            int h=Math.max(1,(int)(original.getHeight()*scale));
            BufferedImage rgb=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
            Graphics2D gg=rgb.createGraphics();gg.setColor(Color.WHITE);gg.fillRect(0,0,w,h);
            gg.drawImage(original,0,0,w,h,null);gg.dispose();
            java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
            ImageIO.write(rgb,"jpeg",bytes);
            if(bytes.size()>1_300_000){warn("Image is too large for the server; choose a smaller photo.");return;}
            String dataUrl="data:image/jpeg;base64,"+Base64.getEncoder().encodeToString(bytes.toByteArray());
            post("/api/web/photos","{\"spotId\":"+quote(id)+",\"dataUrl\":"+quote(dataUrl)+"}",
                    response->JOptionPane.showMessageDialog(frame,"Photo uploaded to the local CHUPA server."));
        } catch(IOException ex){warn("Unable to read photo: "+ex.getMessage());}
    }

    private void submitRating(String id,int value) {
        String payload="{\"spotId\":"+quote(id)+",\"rating\":"+value+"}";
        post("/api/web/ratings",payload,node->{JOptionPane.showMessageDialog(frame,"Your "+value+"-star rating was saved to the local server.");
            fetch("/api/web/ratings",r->{ratingValues.clear();r.fields().forEachRemaining(e->ratingValues.put(e.getKey(),e.getValue()));},err->{});
        });
    }

    private void reportCrowding(String id) {
        String[] choices={"LOW","MODERATE","HIGH"};
        String choice=(String)JOptionPane.showInputDialog(frame,"How crowded is it right now?","Community crowd report",JOptionPane.QUESTION_MESSAGE,null,choices,choices[1]);
        if(choice==null)return;
        post("/api/spaces/"+enc(id)+"/occupancy","{\"level\":\""+choice+"\"}",node->{
            JOptionPane.showMessageDialog(frame,"Crowding report submitted.");refreshForecast();
        });
    }

    private void suggestVending() {
        JTextField place=new JTextField(), contents=new JTextField();
        JPanel form=new JPanel(new GridLayout(0,1));form.add(new JLabel("Building/location"));form.add(place);
        form.add(new JLabel("What does it sell?"));form.add(contents);
        if(JOptionPane.showConfirmDialog(frame,form,"Suggest a vending machine",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;
        post("/api/web/vending","{\"place\":"+quote(place.getText())+",\"items\":"+quote(contents.getText())+"}",n->
            JOptionPane.showMessageDialog(frame,"Vending suggestion saved on the server."));
    }

    private void refreshForecast() {
        if(catalog.isEmpty())return;
        String path="/api/web/busyness?hour="+LocalTime.now().getHour()+"&finals="+finals.isSelected();
        fetch(path,node->{crowdValues.clear();node.path("spaces").fields().forEachRemaining(e->crowdValues.put(e.getKey(),e.getValue().path("percent").asInt()));renderExplore();},err->{});
    }

    private void fetch(String route,Consumer<JsonNode> onSuccess,Consumer<String> onError) {
        HttpRequest req=HttpRequest.newBuilder(URI.create(base+route)).timeout(Duration.ofSeconds(12)).GET().build();
        send(req,onSuccess,onError);
    }
    private void post(String route,String payload,Consumer<JsonNode> onSuccess) {
        HttpRequest req=HttpRequest.newBuilder(URI.create(base+route)).timeout(Duration.ofSeconds(12))
                .header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(payload)).build();
        send(req,onSuccess,err->warn("Server request failed: "+err));
    }
    private void send(HttpRequest req,Consumer<JsonNode> ok,Consumer<String> fail) {
        http.sendAsync(req,HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)).whenComplete((response,error)->{
            SwingUtilities.invokeLater(()->{
                if(error!=null){fail.accept(error.getMessage());return;}
                try{
                    if(response.statusCode()<200||response.statusCode()>=300){fail.accept("HTTP "+response.statusCode()+": "+response.body());return;}
                    ok.accept(json.readTree(response.body()));
                }catch(Exception ex){fail.accept(ex.getMessage());}
            });
        });
    }

    private JPanel scroll(JPanel inner) {
        JPanel holder=new JPanel(new BorderLayout());holder.setBackground(BG);
        JPanel padded=new JPanel(new BorderLayout());padded.setBackground(BG);
        padded.setBorder(new EmptyBorder(28,56,50,56));padded.add(inner,BorderLayout.NORTH);
        JScrollPane scroll=new JScrollPane(padded,JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);scroll.getVerticalScrollBar().setUnitIncrement(22);
        holder.add(scroll);return holder;
    }
    private JPanel vertical(int gap){JPanel p=new JPanel();p.setOpaque(false);p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));p.setBorder(new EmptyBorder(0,0,gap,0));return p;}
    private JLabel txt(String value,int size,int style,Color color){JLabel l=new JLabel(value);l.setFont(new Font("SansSerif",style,size));l.setForeground(color);l.setAlignmentX(Component.LEFT_ALIGNMENT);return l;}
    private JLabel html(String value,int size,Color color){String hex=String.format("#%02x%02x%02x",color.getRed(),color.getGreen(),color.getBlue());return txt("<html><div style='font-size:"+size+"pt;color:"+hex+";'>"+value+"</div></html>",size,Font.BOLD,color);}
    private JButton button(String label,boolean primary){JButton b=new JButton(label);b.setFocusPainted(false);b.setFont(new Font("SansSerif",Font.BOLD,13));b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));b.setBackground(primary?MINT:PANEL);b.setForeground(primary?BG:LIGHT);b.setOpaque(true);b.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(primary?MINT:LINE),new EmptyBorder(11,15,11,15)));return b;}
    private void styleInput(JTextField field){field.setFont(new Font("SansSerif",Font.PLAIN,15));field.setBackground(SURFACE);field.setForeground(LIGHT);field.setCaretColor(MINT);field.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE),new EmptyBorder(12,15,12,15)));}
    private void styleCombo(JComboBox<String> combo){combo.setFont(new Font("SansSerif",Font.PLAIN,13));combo.setBackground(SURFACE);combo.setForeground(LIGHT);combo.setMaximumSize(new Dimension(Integer.MAX_VALUE,43));combo.setPreferredSize(new Dimension(260,43));}
    private static String enc(String s){return URLEncoder.encode(s,StandardCharsets.UTF_8).replace("+","%20");}
    private String quote(String s){try{return json.writeValueAsString(s);}catch(Exception e){return "\"\"";}}
    private static String escape(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;");}
    private void warn(String msg){JOptionPane.showMessageDialog(frame,msg,"CHUPA",JOptionPane.WARNING_MESSAGE);}
}
