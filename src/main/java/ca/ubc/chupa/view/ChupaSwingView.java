package ca.ubc.chupa.view;

import ca.ubc.chupa.model.StudySpot;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.SwingWorker;
import javax.imageio.ImageIO;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * CHUPA's discovery-first Swing frontend.
 *
 * Integration boundary: implements the unmodified StudySpotView contract. The
 * controller owns filtering, HTTP requests, recommendations and persistence.
 * The view never assumes a backend DTO shape beyond the existing StudySpot.
 * All public show* methods are marshalled to Swing's event-dispatch thread.
 */
public final class ChupaSwingView extends JPanel implements StudySpotView {
    private static final long serialVersionUID = 1L;
    private static final Color PAPER = color(0xF4F7F5);
    private static final Color WHITE = Color.WHITE;
    private static final Color INK = color(0x132A28);
    private static final Color SOFT_INK = color(0x586561);
    private static final Color MUTED = color(0x81908A);
    private static final Color HAIRLINE = color(0xE5EAF2);
    private static final Color BLUE = color(0x2563A8);
    private static final Color GREEN = color(0x097C64);
    private static final Color MINT = color(0xDAF5E9);
    private static final Color LIME = color(0xDDF2BB);

    private final JTextField searchField = new PlaceholderSearch();
    private final FilterToggle individual = new FilterToggle("Individual study");
    private final FilterToggle group = new FilterToggle("Group study");
    private final FilterToggle outlets = new FilterToggle("Charging outlets");
    private final JLabel status = label("CONNECTING", 11, Font.BOLD, MUTED);
    private final JLabel sectionTitle = label("Explore campus", 30, Font.BOLD, INK);
    private final JLabel sectionSubtitle = label("Discover the spots that fit your day.", 14, Font.PLAIN, MUTED);
    private final JLabel count = label("", 13, Font.PLAIN, MUTED);
    private final JLabel activeFilterText = label("", 12, Font.PLAIN, GREEN);
    private final JButton refineButton = outlineButton("Filters  +");
    private final JButton resetButton = outlineButton("Clear all");
    private final JPanel filterPanel = new JPanel();
    private final JPanel filterSummary = transparent(new FlowLayout(FlowLayout.LEFT, 12, 0));
    private final JPanel resultGrid = transparent();
    private final WidthTrackingPanel content = new WidthTrackingPanel();
    private final Timer debounce;
    private final JPanel pageDeck = new JPanel(new CardLayout());
    private final DiscoveryHomePanel homePage = new DiscoveryHomePanel();
    private final FocusFlowPanel focusPage = new FocusFlowPanel();
    private final CampusGuidePanel campusGuide = new CampusGuidePanel();
    private final JButton guideTab = navButton("Campus guide");
    private final JButton foodTab = navButton("Food & coffee");
    private final JButton homeTab = navButton("Home");
    private final JButton exploreTab = navButton("Explore");
    private final JButton matchTab = navButton("Find my spot");
    private Consumer<FocusAnswers> focusListener;
    private String currentPage = "home";

    private Consumer<UiFilters> searchListener = ignored -> {};
    private Consumer<String> selectionListener = ignored -> {};
    private Runnable refreshListener = () -> {};
    private BiConsumer<String, SpotDisplay.Crowd> occupancyListener;
    private BiConsumer<String, ReviewDraft> reviewListener;
    private Consumer<SpotDisplay> mapListener;

    private List<SpotDisplay> visibleSpaces = List.of();
    private final Map<String, Integer> photoPositions = new HashMap<>();
    private String selectedId;
    private SpotDisplay selectedSpot;
    private String errorText;
    private boolean noMatches;
    private boolean previewMode;
    private boolean showingRecommendations;
    private boolean suppressSearch;
    private boolean filtersExpanded;
    private int gridColumns = 3;
    private JDialog detailDialog;

    public ChupaSwingView() {
        setLayout(new BorderLayout());
        setOpaque(true);
        setBackground(PAPER);
        debounce = new Timer(230, e -> notifySearch());
        debounce.setRepeats(false);
        add(buildHeader(), BorderLayout.NORTH);

        content.setOpaque(true);
        content.setBackground(PAPER);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBorder(BorderFactory.createEmptyBorder(42, 60, 68, 60));
        content.add(buildExploreHeading());
        content.add(verticalGap(17));
        content.add(buildFilterPanel());
        content.add(buildFilterSummary());
        content.add(resultGrid);
        content.add(verticalGap(40));
        content.add(buildFooter());

        JScrollPane scroll = new JScrollPane(content,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(PAPER);
        scroll.getVerticalScrollBar().setUnitIncrement(25);
        softenScrollBar(scroll);
        pageDeck.setOpaque(false);
        pageDeck.add(homePage, "home");
        pageDeck.add(scroll, "explore");
        pageDeck.add(focusPage, "match");
        pageDeck.add(campusGuide, "guide");
        pageDeck.add(campusGuide.foodPage(), "food");
        add(pageDeck, BorderLayout.CENTER);

        homePage.onMatch(() -> showPage("match"));
        homePage.onBrowse(() -> showPage("explore"));
        homePage.onSelect(id -> {
            for (SpotDisplay spot : visibleSpaces) {
                if (spot.id.equals(id)) { selectSpace(spot); return; }
            }
        });
        homePage.onIntent(this::showIntent);
        focusPage.setOnExit(() -> showPage("home"));
        focusPage.setOnComplete(this::completeFocus);
        homeTab.addActionListener(e -> showPage("home"));
        exploreTab.addActionListener(e -> showPage("explore"));
        matchTab.addActionListener(e -> showPage("match"));
        guideTab.addActionListener(e -> showPage("guide"));
        foodTab.addActionListener(e -> showPage("food"));
        updateNavigation();

        searchField.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { changed(); }
            public void removeUpdate(DocumentEvent e) { changed(); }
            public void changedUpdate(DocumentEvent e) { changed(); }
            private void changed() {
                if (!suppressSearch) {
                    if (!searchField.getText().isBlank()) showPage("explore");
                    debounce.restart();
                }
            }
        });
        for (FilterToggle toggle : new FilterToggle[]{individual, group, outlets}) {
            toggle.addActionListener(e -> { updateFilterBadge(); notifySearch(); });
        }
        content.addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) { relayoutCards(); }
        });
        renderCards();
    }

    /** Connects the immersive campus directory to the same Java server as the main application. */
    public void setCampusServerUrl(String url) { campusGuide.connect(url); }

    /** Optional: engine-specific match computation, wired by the data integration layer. */
    public void setFocusListener(Consumer<FocusAnswers> listener) {
        focusListener = Objects.requireNonNull(listener);
    }
    /** Switches between curated landing, full Explore, and guided preferences. */
    public void showPage(String page) {
        if (!page.equals("home") && !page.equals("explore") && !page.equals("match")
                && !page.equals("guide") && !page.equals("food"))
            throw new IllegalArgumentException("Unknown page: " + page);
        currentPage = page;
        ((CardLayout)pageDeck.getLayout()).show(pageDeck, page);
        updateNavigation();
    }
    private void updateNavigation() {
        homeTab.setForeground(currentPage.equals("home") ? color(0x80E7C2) : color(0xD3DEE9));
        exploreTab.setForeground(currentPage.equals("explore") ? color(0x80E7C2) : color(0xD3DEE9));
        matchTab.setForeground(currentPage.equals("match") ? color(0x80E7C2) : color(0xD3DEE9));
        guideTab.setForeground(currentPage.equals("guide") ? color(0x80E7C2) : color(0xD3DEE9));
        foodTab.setForeground(currentPage.equals("food") ? color(0x80E7C2) : color(0xD3DEE9));
    }
    private void showIntent(String intent) {
        suppressSearch = true;
        searchField.setText("");
        individual.setSelected(intent.equals("solo"));
        group.setSelected(intent.equals("group"));
        outlets.setSelected(intent.equals("outlets"));
        suppressSearch = false;
        updateFilterBadge();
        showPage("explore");
        notifySearch();
    }
    private void completeFocus(FocusAnswers answers) {
        if (focusListener != null) {
            showPage("explore");
            focusListener.accept(answers);
        } else {
            // Legacy controller supports exactly these hard constraints.
            // No scores are invented; the other answers remain unused until
            // the recommendation service has been integrated.
            suppressSearch = true;
            searchField.setText("");
            individual.setSelected(answers.individualRequired());
            group.setSelected(answers.groupRequired());
            outlets.setSelected(answers.outletsRequired());
            suppressSearch = false;
            updateFilterBadge();
            showPage("explore");
            notifySearch();
            JOptionPane.showMessageDialog(this,
                    "Showing spaces that meet your supported requirements.\n"
                    + "Personalized scoring will appear when the recommendation engine is connected.",
                    "Your shortlist", JOptionPane.INFORMATION_MESSAGE);
        }
    }
    private static JButton navButton(String title) {
        JButton b = new JButton(title);
        b.setFont(ChupaTheme.font(14,true));
        b.setOpaque(false);b.setContentAreaFilled(false);b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(BorderFactory.createEmptyBorder(13,8,13,8));
        return b;
    }
    public void setSearchListener(Consumer<UiFilters> listener) {
        searchListener = Objects.requireNonNull(listener);
    }
    public void setSelectionListener(Consumer<String> listener) {
        selectionListener = Objects.requireNonNull(listener);
    }
    public void setRefreshListener(Runnable listener) {
        refreshListener = Objects.requireNonNull(listener);
    }
    /** Enabled only if the backend has a real occupancy write endpoint. */
    public void setOccupancyReportListener(BiConsumer<String, SpotDisplay.Crowd> listener) {
        occupancyListener = listener;
        refreshOpenDetails();
    }
    /** Enabled only if the backend has a real review write endpoint. */
    public void setReviewSubmissionListener(BiConsumer<String, ReviewDraft> listener) {
        reviewListener = listener;
        refreshOpenDetails();
    }
    /** Enabled only for records with real coordinates and a registered handler. */
    public void setMapListener(Consumer<SpotDisplay> listener) {
        mapListener = listener;
        refreshOpenDetails();
    }
    public UiFilters getFilters() {
        return new UiFilters(searchField.getText(), individual.isSelected(),
                group.isSelected(), outlets.isSelected());
    }
    public void setLoading(boolean loading) {
        onUi(() -> {
            status.setText(loading ? "LOADING SPACES" :
                    previewMode ? "SAMPLE PREVIEW" : "CATALOG READY");
            status.setForeground(loading ? color(0xAB7834) : GREEN);
        });
    }

    @Override public void showResults(List<StudySpot> results) {
        Objects.requireNonNull(results, "results");
        List<SpotDisplay> adapted = new ArrayList<>();
        for (StudySpot spot : results) adapted.add(StudySpotPresentationMapper.fromModel(spot));
        onUi(() -> displayResults(adapted, false, false));
    }
    @Override public void showDetails(StudySpot spot) {
        Objects.requireNonNull(spot, "spot");
        SpotDisplay adapted = StudySpotPresentationMapper.fromModel(spot);
        onUi(() -> {
            // The controller may retrieve a base StudySpot after richer results
            // were shown. Preserve optional processing outputs for the same ID.
            SpotDisplay resolved = adapted;
            if (selectedSpot != null && selectedSpot.id.equals(adapted.id)) {
                resolved = adapted.toBuilder()
                        .recommendationScore(selectedSpot.recommendationScore)
                        .distanceKm(selectedSpot.distanceKm)
                        .coordinates(selectedSpot.latitude, selectedSpot.longitude)
                        .sourceLabel(selectedSpot.sourceLabel).build();
            }
            selectedId = resolved.id;
            selectedSpot = resolved;
            refreshOpenDetails();
        });
    }
    @Override public void showError(String message) {
        if (message == null || message.isBlank()) throw new IllegalArgumentException("message required");
        onUi(() -> {
            errorText = message;
            noMatches = false;
            showPage("explore");
            closeOpenDetails();
            status.setText("CONNECTION ISSUE");
            status.setForeground(color(0xBA654D));
            renderCards();
        });
    }
    @Override public void showNoMatches() {
        onUi(() -> {
            visibleSpaces = List.of();
            noMatches = true;
            errorText = null;
            closeOpenDetails();
            renderCards();
        });
    }

    /** Ranked scores and ordering are supplied by the backend, never calculated here. */
    public void showRecommendations(List<SpotDisplay> ranked) {
        Objects.requireNonNull(ranked, "ranked");
        onUi(() -> displayResults(ranked, false, true));
    }
    public void showExtendedResults(List<SpotDisplay> spots) {
        Objects.requireNonNull(spots, "spots");
        onUi(() -> displayResults(spots, false, false));
    }
    public <T> void showAdaptedResults(Iterable<T> records,
            Function<? super T, ? extends SpotDisplay> adapter) {
        showAdapted(records, adapter, false);
    }
    public <T> void showAdaptedRecommendations(Iterable<T> records,
            Function<? super T, ? extends SpotDisplay> adapter) {
        showAdapted(records, adapter, true);
    }
    private <T> void showAdapted(Iterable<T> records,
            Function<? super T, ? extends SpotDisplay> adapter, boolean recommendations) {
        Objects.requireNonNull(records, "records");
        Objects.requireNonNull(adapter, "adapter");
        List<SpotDisplay> mapped = new ArrayList<>();
        for (T record : records) {
            mapped.add(Objects.requireNonNull(adapter.apply(record), "null adapted record"));
        }
        onUi(() -> displayResults(mapped, false, recommendations));
    }
    /** Fictional fixtures are used exclusively by the isolated preview launcher. */
    public void showPreviewResults(List<SpotDisplay> spaces) {
        Objects.requireNonNull(spaces, "spaces");
        onUi(() -> displayResults(spaces, true, false));
    }
    private void displayResults(List<SpotDisplay> incoming, boolean preview, boolean recommended) {
        visibleSpaces = List.copyOf(incoming);
        previewMode = preview;
        showingRecommendations = recommended;
        errorText = null;
        noMatches = visibleSpaces.isEmpty();
        sectionTitle.setText(recommended ? "Your recommended spaces" : "Explore campus");
        sectionSubtitle.setText(recommended
                ? "Ranked with available data; some quiz preferences are not scored yet."
                : "Discover the spots that fit your day.");
        status.setText(preview ? "SAMPLE PREVIEW" : "CATALOG READY");
        status.setForeground(preview ? color(0x647B64) : GREEN);
        // A new list does not automatically select a location or open a detail panel.
        if (selectedId != null) {
            selectedSpot = null;
            for (SpotDisplay spot : visibleSpaces) {
                if (spot.id.equals(selectedId)) { selectedSpot = spot; break; }
            }
            if (selectedSpot == null) closeOpenDetails();
        }
        renderCards();
        homePage.updateSpaces(visibleSpaces);
        refreshOpenDetails();
    }

    private JComponent buildHeader() {
        Color night = color(0x0A1725);
        JPanel header = new JPanel(new BorderLayout(16,0));
        header.setOpaque(true);header.setBackground(night);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0,0,1,0,color(0x203243)),
                BorderFactory.createEmptyBorder(10,52,10,52)));
        header.setPreferredSize(new Dimension(1430,80));
        JPanel left = transparent(new FlowLayout(FlowLayout.LEFT,40,0));
        JPanel identity = transparent(new FlowLayout(FlowLayout.LEFT,10,2));
        identity.add(new BrandMark());identity.add(label("CHUPA",25,Font.BOLD,WHITE));
        left.add(identity);
        JPanel nav = transparent(new FlowLayout(FlowLayout.LEFT,22,9));
        nav.add(homeTab);nav.add(matchTab);nav.add(exploreTab);nav.add(guideTab);nav.add(foodTab);
        left.add(nav);
        header.add(left,BorderLayout.WEST);

        JPanel right = transparent(new FlowLayout(FlowLayout.RIGHT,14,2));
        ChupaTheme.RoundedPanel searchBox = new ChupaTheme.RoundedPanel(
                color(0x26313F),color(0x3A4858),22);
        searchBox.setLayout(new BorderLayout(10,0));
        searchBox.setBorder(BorderFactory.createEmptyBorder(0,14,0,13));
        SearchMark icon = new SearchMark();icon.setPreferredSize(new Dimension(22,22));
        searchBox.add(icon,BorderLayout.WEST);
        searchField.setFont(ChupaTheme.font(13,false));
        searchField.setForeground(WHITE);searchField.setCaretColor(WHITE);
        searchField.setOpaque(false);searchField.setBorder(null);
        searchField.setToolTipText("Search by building or study-space name");
        searchField.getAccessibleContext().setAccessibleName("Search study spaces");
        searchBox.add(searchField,BorderLayout.CENTER);
        searchBox.setPreferredSize(new Dimension(278,46));
        right.add(searchBox);
        JButton begin = new JButton("Get started  →");
        begin.setFont(ChupaTheme.font(14,true));
        begin.setForeground(WHITE);begin.setBackground(color(0x079D76));
        begin.setBorder(BorderFactory.createEmptyBorder(14,22,14,22));
        begin.setFocusPainted(false);
        begin.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        begin.addActionListener(e -> showPage("match"));
        right.add(begin);
        JButton compactSearch = new JButton("Search");
        compactSearch.setFont(ChupaTheme.font(13,true));
        compactSearch.setForeground(WHITE);
        compactSearch.setBackground(color(0x26313F));
        compactSearch.setBorder(BorderFactory.createEmptyBorder(14,18,14,18));
        compactSearch.setFocusPainted(false);
        compactSearch.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        compactSearch.getAccessibleContext().setAccessibleName("Search study spaces");
        compactSearch.addActionListener(e -> {
            String q=JOptionPane.showInputDialog(this,"Find a study space or building",searchField.getText());
            if(q!=null){ searchField.setText(q); showPage("explore"); }
        });
        right.add(compactSearch);
        header.add(right,BorderLayout.EAST);
        Runnable adapt = () -> {
            boolean wide = header.getWidth() >= 1260;
            searchBox.setVisible(wide);
            begin.setVisible(wide);
            compactSearch.setVisible(!wide);
        };
        header.addComponentListener(new ComponentAdapter(){
            @Override public void componentResized(ComponentEvent e){adapt.run();}
        });
        adapt.run();
        return header;
    }
    /** Vector icon: avoids font-dependent missing glyphs on Windows. */
    private static JButton iconButton(String kind) {
        JButton b = new JButton() {
            @Override protected void paintComponent(Graphics gr) {
                Graphics2D g=(Graphics2D)gr.create();quality(g);
                g.setColor(new Color(0xE7F4EE));g.fillRoundRect(0,0,getWidth(),getHeight(),16,16);
                g.setColor(GREEN);g.setStroke(new BasicStroke(2.4f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
                int x=getWidth()/2,y=getHeight()/2;
                g.drawArc(x-8,y-8,16,16,40,290);
                g.drawLine(x+5,y-8,x+9,y-7);g.drawLine(x+9,y-7,x+8,y-12);
                g.dispose();
            }
        };
        b.setPreferredSize(new Dimension(47,47));b.setOpaque(false);b.setContentAreaFilled(false);
        b.setBorderPainted(false);b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));return b;
    }

    private JComponent buildIntro() {
        JPanel root = transparent(new BorderLayout(24, 0));
        root.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.setMaximumSize(new Dimension(Integer.MAX_VALUE, 236));
        root.setPreferredSize(new Dimension(1200, 236));

        JPanel words = transparent();
        words.setLayout(new BoxLayout(words, BoxLayout.Y_AXIS));
        words.add(label("CHUPA  /  THE UBC CAMPUS GUIDE", 11, Font.BOLD, BLUE));
        words.add(verticalGap(14));
        words.add(label("Find your place.", 53, Font.BOLD, INK));
        words.add(verticalGap(10));
        words.add(label("A little less searching. A lot more studying.", 19, Font.PLAIN, SOFT_INK));
        words.add(verticalGap(17));
        JPanel statusRow = transparent(new FlowLayout(FlowLayout.LEFT, 8, 0));
        JLabel dot = label("●", 10, Font.BOLD, GREEN);
        statusRow.add(dot);
        statusRow.add(status);
        statusRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        words.add(statusRow);
        root.add(words, BorderLayout.CENTER);

        IntroArt art = new IntroArt();
        art.setPreferredSize(new Dimension(360, 232));
        root.add(art, BorderLayout.EAST);
        return root;
    }

    private JComponent buildExploreHeading() {
        JPanel header = transparent(new BorderLayout(0, 9));
        header.setAlignmentX(Component.LEFT_ALIGNMENT);
        header.setMaximumSize(new Dimension(Integer.MAX_VALUE, 65));
        JPanel names = transparent();
        names.setLayout(new BoxLayout(names, BoxLayout.Y_AXIS));
        names.add(sectionTitle);
        names.add(verticalGap(4));
        names.add(sectionSubtitle);
        header.add(names, BorderLayout.WEST);
        JPanel right=transparent(new FlowLayout(FlowLayout.RIGHT,14,0));
        right.add(count);
        refineButton.setToolTipText("Open study-space filters");
        refineButton.addActionListener(e->{showPage("explore");toggleFilters();});
        right.add(refineButton);
        JButton refresh=iconButton("refresh");
        refresh.setToolTipText("Refresh study-space catalog");
        refresh.getAccessibleContext().setAccessibleName("Refresh study-space catalog");
        refresh.addActionListener(e->{SpotPhotoCatalog.clearCache();refreshListener.run();});
        right.add(refresh);
        header.add(right,BorderLayout.EAST);
        return header;
    }

    private JComponent buildFilterPanel() {
        filterPanel.setLayout(new BorderLayout());
        filterPanel.setBackground(WHITE);
        filterPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 1, 1, 1, HAIRLINE),
                BorderFactory.createEmptyBorder(17, 21, 18, 21)));
        filterPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        filterPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 92));
        filterPanel.setPreferredSize(new Dimension(1200, 92));
        JPanel heading = transparent(new BorderLayout());
        heading.add(label("What matters to you?", 14, Font.BOLD, INK), BorderLayout.WEST);
        JButton done = subtleButton("Done");
        done.addActionListener(e -> toggleFilters());
        heading.add(done, BorderLayout.EAST);
        filterPanel.add(heading, BorderLayout.NORTH);
        JPanel switches = transparent(new FlowLayout(FlowLayout.LEFT, 10, 8));
        switches.add(individual);
        switches.add(group);
        switches.add(outlets);
        resetButton.addActionListener(e -> clearSearch());
        switches.add(resetButton);
        filterPanel.add(switches, BorderLayout.CENTER);
        filterPanel.setVisible(false);
        return filterPanel;
    }
    private JComponent buildFilterSummary() {
        filterSummary.setAlignmentX(Component.LEFT_ALIGNMENT);
        filterSummary.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        filterSummary.add(activeFilterText);
        JButton clear = subtleButton("Reset filters");
        clear.addActionListener(e -> clearSearch());
        filterSummary.add(clear);
        filterSummary.setVisible(false);
        return filterSummary;
    }
    private JComponent buildFooter() {
        JPanel footer = transparent(new BorderLayout());
        footer.setAlignmentX(Component.LEFT_ALIGNMENT);
        footer.setMaximumSize(new Dimension(Integer.MAX_VALUE, 62));
        footer.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, HAIRLINE));
        JLabel note = label("Made to make finding focus a little easier.", 12, Font.PLAIN, MUTED);
        note.setBorder(BorderFactory.createEmptyBorder(21, 0, 10, 0));
        footer.add(note, BorderLayout.WEST);
        JLabel name = label("CHUPA · UBC", 11, Font.BOLD, GREEN);
        name.setBorder(BorderFactory.createEmptyBorder(21, 0, 10, 0));
        footer.add(name, BorderLayout.EAST);
        return footer;
    }

    private void toggleFilters() {
        showPage("explore");
        filtersExpanded = !filtersExpanded;
        filterPanel.setVisible(filtersExpanded);
        refineButton.setText(filtersExpanded ? "Filters  −" : filterTitle());
        updateFilterBadge();
        content.revalidate();
        content.repaint();
    }
    private void clearSearch() {
        suppressSearch = true;
        debounce.stop();
        searchField.setText("");
        individual.setSelected(false);
        group.setSelected(false);
        outlets.setSelected(false);
        suppressSearch = false;
        updateFilterBadge();
        notifySearch();
    }
    private void notifySearch() {
        if (suppressSearch) return;
        debounce.stop();
        searchListener.accept(getFilters());
    }
    private String filterTitle() {
        int n = (individual.isSelected() ? 1 : 0) +
                (group.isSelected() ? 1 : 0) + (outlets.isSelected() ? 1 : 0);
        return n == 0 ? "Filters  +" : "Filters  (" + n + ")";
    }
    private void updateFilterBadge() {
        refineButton.setText(filtersExpanded ? "Filters  −" : filterTitle());
        List<String> names = new ArrayList<>();
        if (individual.isSelected()) names.add("Individual study");
        if (group.isSelected()) names.add("Group study");
        if (outlets.isSelected()) names.add("Charging outlets");
        activeFilterText.setText("Showing: " + String.join(" · ", names));
        filterSummary.setVisible(!names.isEmpty() && !filtersExpanded);
        content.revalidate();
    }

    private void relayoutCards() {
        int width = content.getWidth();
        int wanted = width >= 1110 ? 3 : width >= 670 ? 2 : 1;
        if (wanted != gridColumns) {
            gridColumns = wanted;
            renderCards();
        }
    }
    private void renderCards() {
        resultGrid.removeAll();
        resultGrid.setAlignmentX(Component.LEFT_ALIGNMENT);
        int n = visibleSpaces.size();
        count.setText(n + (n == 1 ? " SPACE" : " SPACES"));
        if (errorText != null) {
            resultGrid.setLayout(new GridLayout(1, 1));
            resultGrid.add(emptyState("A connection hiccup.", errorText,
                    "Check your connection and try refreshing."));
        } else if (n == 0) {
            resultGrid.setLayout(new GridLayout(1, 1));
            resultGrid.add(emptyState(noMatches ? "Nothing quite matches." : "Ready when you are.",
                    noMatches ? "No study spaces match your search." :
                            "Refresh to load study spaces from the CHUPA server.",
                    noMatches ? "Try a different search, or change your filters." :
                            "A better study session starts with the right space."));
        } else {
            resultGrid.setLayout(new GridLayout(0, gridColumns, 22, 23));
            for (SpotDisplay spot : visibleSpaces) resultGrid.add(new SpaceTile(spot));
        }
        resultGrid.revalidate();
        resultGrid.repaint();
        content.revalidate();
    }
    private JComponent emptyState(String title, String message, String helper) {
        ChupaTheme.RoundedPanel box = new ChupaTheme.RoundedPanel(WHITE, HAIRLINE, 24);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.setBorder(BorderFactory.createEmptyBorder(54, 38, 52, 38));
        JLabel circle = label("◎", 36, Font.PLAIN, GREEN);
        circle.setAlignmentX(Component.CENTER_ALIGNMENT);
        box.add(circle);
        box.add(verticalGap(10));
        JLabel heading = label(title, 24, Font.BOLD, INK);
        heading.setAlignmentX(Component.CENTER_ALIGNMENT);
        box.add(heading);
        box.add(verticalGap(12));
        JLabel body = label(message, 14, Font.PLAIN, SOFT_INK);
        body.setAlignmentX(Component.CENTER_ALIGNMENT);
        box.add(body);
        box.add(verticalGap(8));
        JLabel tip = label(helper, 12, Font.PLAIN, MUTED);
        tip.setAlignmentX(Component.CENTER_ALIGNMENT);
        box.add(tip);
        box.setPreferredSize(new Dimension(880, 280));
        return box;
    }

    private void selectSpace(SpotDisplay spot) {
        selectedId = spot.id;
        selectedSpot = spot;
        openDetailDialog();
        selectionListener.accept(spot.id);
    }
    private void openDetailDialog() {
        if (selectedSpot == null) return;
        if (detailDialog != null) detailDialog.dispose();
        detailDialog = new JDialog(SwingUtilities.getWindowAncestor(this),
                "CHUPA · " + selectedSpot.name, java.awt.Dialog.ModalityType.MODELESS);
        detailDialog.setContentPane(buildDetailLayout(selectedSpot));
        detailDialog.setMinimumSize(new Dimension(680, 530));
        detailDialog.setSize(910, 680);
        detailDialog.setLocationRelativeTo(this);
        detailDialog.setVisible(true);
    }
    private void closeOpenDetails() {
        if (detailDialog != null) detailDialog.dispose();
        detailDialog = null;
        selectedId = null;
        selectedSpot = null;
    }
    private void refreshOpenDetails() {
        if (detailDialog == null || !detailDialog.isDisplayable() || selectedSpot == null) return;
        detailDialog.setContentPane(buildDetailLayout(selectedSpot));
        detailDialog.revalidate();
        detailDialog.repaint();
    }
    /** Public for screenshot automation; simply opens the first preview record. */
    public void openFirstSpaceForPreview() {
        if (!visibleSpaces.isEmpty()) selectSpace(visibleSpaces.get(0));
    }
    private JComponent buildDetailLayout(SpotDisplay spot) {
        JPanel shell = new JPanel(new BorderLayout());
        shell.setBackground(WHITE);
        JPanel visual = new JPanel(new BorderLayout());
        visual.setBackground(color(0xE4EBE4));
        visual.setPreferredSize(new Dimension(325, 640));
        visual.add(new PhotoCarousel(spot, true, null), BorderLayout.CENTER);
        JPanel visualFooter = transparent();
        visualFooter.setLayout(new BoxLayout(visualFooter, BoxLayout.Y_AXIS));
        visualFooter.setBorder(BorderFactory.createEmptyBorder(0, 28, 32, 20));
        visualFooter.add(label("YOUR NEXT PLACE TO FOCUS", 11, Font.BOLD, color(0x365C4D)));
        visualFooter.add(verticalGap(10));
        visualFooter.add(label("Space to think.", 27, Font.BOLD, INK));
        visual.add(visualFooter, BorderLayout.SOUTH);
        shell.add(visual, BorderLayout.WEST);

        WidthTrackingPanel right = new WidthTrackingPanel();
        right.setLayout(new BoxLayout(right, BoxLayout.Y_AXIS));
        right.setOpaque(true);
        right.setBackground(WHITE);
        right.setBorder(BorderFactory.createEmptyBorder(26, 34, 36, 34));
        JPanel top = transparent(new BorderLayout());
        top.add(label("STUDY SPACE  /  UBC", 11, Font.BOLD, GREEN), BorderLayout.WEST);
        JButton close = subtleButton("Close  ×");
        close.addActionListener(e -> { if (detailDialog != null) detailDialog.dispose(); });
        top.add(close, BorderLayout.EAST);
        top.setAlignmentX(Component.LEFT_ALIGNMENT);
        top.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        right.add(top);
        right.add(verticalGap(22));
        JLabel name = label("<html><div style='width:465px'>" + html(spot.name) + "</div></html>",
                30, Font.BOLD, INK);
        right.add(name);
        right.add(verticalGap(6));
        right.add(label(spot.building, 14, Font.PLAIN, MUTED));
        right.add(verticalGap(20));
        JPanel chips = transparent(new FlowLayout(FlowLayout.LEFT, 8, 0));
        chips.setAlignmentX(Component.LEFT_ALIGNMENT);
        chips.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        chips.add(crowdBadge(spot.crowd, true));
        if (spot.recommendationScore != null) {
            chips.add(token(spot.recommendationScore + "% match", MINT, GREEN));
        }
        right.add(chips);
        right.add(verticalGap(9));
        right.add(label(spot.sourceLabel != null ? spot.sourceLabel :
                "Recorded category · Not a live occupancy feed", 11, Font.PLAIN, MUTED));
        if (spot.distanceKm != null) {
            right.add(verticalGap(7));
            right.add(label(String.format(Locale.US, "Straight-line distance · %.2f km", spot.distanceKm),
                    11, Font.PLAIN, MUTED));
        }
        right.add(verticalGap(24));
        right.add(smallHeading("THE ESSENTIALS"));
        right.add(verticalGap(10));
        JPanel amenities = transparent(new GridLayout(1, 3, 9, 0));
        amenities.setAlignmentX(Component.LEFT_ALIGNMENT);
        amenities.add(amenity("Solo study", spot.individual));
        amenities.add(amenity("Group study", spot.group));
        amenities.add(amenity("Outlets", spot.outlets));
        amenities.setMaximumSize(new Dimension(Integer.MAX_VALUE, 73));
        right.add(amenities);
        right.add(verticalGap(27));
        right.add(smallHeading("OPENING HOURS"));
        right.add(verticalGap(12));
        for (DayOfWeek day : DayOfWeek.values()) {
            SpotDisplay.Hours hours = spot.weeklyHours.get(day);
            String value = hours == null ? "Unavailable" : hours.closed ? "Closed" :
                    (hours.opens == null || hours.closes == null ? "Unavailable" :
                            hours.opens + " – " + hours.closes);
            JPanel row = transparent(new BorderLayout());
            String dayName = day.name().substring(0, 1) + day.name().substring(1).toLowerCase(Locale.ROOT);
            row.add(label(dayName, 12, Font.PLAIN, SOFT_INK), BorderLayout.WEST);
            row.add(label(value, 12, Font.PLAIN, SOFT_INK), BorderLayout.EAST);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 21));
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            right.add(row);
            right.add(verticalGap(5));
        }
        right.add(verticalGap(8));
        right.add(label("Weekly schedule only. Holidays may differ.", 11, Font.PLAIN, MUTED));
        if (occupancyListener != null || reviewListener != null ||
                (mapListener != null && spot.latitude != null)) {
            right.add(verticalGap(26));
            right.add(smallHeading("MORE ABOUT THIS SPACE"));
            right.add(verticalGap(13));
            JPanel actions = transparent(new FlowLayout(FlowLayout.LEFT, 8, 0));
            actions.setAlignmentX(Component.LEFT_ALIGNMENT);
            actions.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
            if (occupancyListener != null) {
                JButton report = solidButton("Report crowding", true);
                report.addActionListener(e -> reportCrowding(spot));
                actions.add(report);
            }
            if (reviewListener != null) {
                JButton review = outlineButton("Write a review");
                review.addActionListener(e -> submitReview(spot));
                actions.add(review);
            }
            if (mapListener != null && spot.latitude != null) {
                JButton map = outlineButton("View map >");
                map.addActionListener(e -> mapListener.accept(spot));
                actions.add(map);
            }
            right.add(actions);
        }
        right.add(Box.createVerticalGlue());
        JScrollPane pane = new JScrollPane(right,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        pane.setBorder(null);
        pane.getViewport().setBackground(WHITE);
        pane.getVerticalScrollBar().setUnitIncrement(15);
        softenScrollBar(pane);
        shell.add(pane, BorderLayout.CENTER);
        return shell;
    }
    private JComponent amenity(String title, boolean yes) {
        ChupaTheme.RoundedPanel box = new ChupaTheme.RoundedPanel(yes ? color(0xEFF6EE) :
                color(0xF5F6F4), null, 15);
        box.setBorder(BorderFactory.createEmptyBorder(13, 12, 13, 8));
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.add(label(yes ? "Available" : "Not listed", 12, Font.BOLD, yes ? GREEN : MUTED));
        box.add(verticalGap(4));
        box.add(label(title, 11, Font.PLAIN, yes ? INK : MUTED));
        return box;
    }
    private void reportCrowding(SpotDisplay spot) {
        if (occupancyListener == null) return;
        Object[] opts = {"Low", "Moderate", "High"};
        int choice = JOptionPane.showOptionDialog(this,
                "How crowded is " + spot.name + " right now?",
                "Share a crowding report", JOptionPane.DEFAULT_OPTION,
                JOptionPane.QUESTION_MESSAGE, null, opts, opts[1]);
        if (choice >= 0 && choice <= 2) {
            occupancyListener.accept(spot.id, SpotDisplay.Crowd.values()[choice]);
        }
    }
    private void submitReview(SpotDisplay spot) {
        if (reviewListener == null) return;
        JComboBox<String> rating = new JComboBox<>(new String[]{"1 star", "2 stars",
                "3 stars", "4 stars", "5 stars"});
        rating.setSelectedIndex(4);
        JTextArea comment = new JTextArea(5, 28);
        comment.setLineWrap(true);
        comment.setWrapStyleWord(true);
        JPanel form = new JPanel(new BorderLayout(0, 10));
        form.add(rating, BorderLayout.NORTH);
        form.add(new JScrollPane(comment), BorderLayout.CENTER);
        if (JOptionPane.showConfirmDialog(this, form, "Review " + spot.name,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            try {
                reviewListener.accept(spot.id,
                        new ReviewDraft(rating.getSelectedIndex() + 1, comment.getText()));
            } catch (IllegalArgumentException e) {
                JOptionPane.showMessageDialog(this, e.getMessage(), "Invalid review",
                        JOptionPane.WARNING_MESSAGE);
            }
        }
    }

    private final class SpaceTile extends ChupaTheme.RoundedPanel {
        private SpaceTile(SpotDisplay spot) {
            super(WHITE, HAIRLINE, 24);
            setLayout(new BorderLayout());
            setPreferredSize(new Dimension(345, 298));
            setMinimumSize(new Dimension(215, 298));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            PhotoCarousel photos = new PhotoCarousel(spot, false, () -> selectSpace(spot));
            photos.setPreferredSize(new Dimension(360, 174));
            add(photos, BorderLayout.NORTH);

            JPanel bottom = transparent();
            bottom.setLayout(new BoxLayout(bottom, BoxLayout.Y_AXIS));
            bottom.setBorder(BorderFactory.createEmptyBorder(15, 19, 16, 19));
            JLabel location = label("UBC CAMPUS", 10, Font.BOLD, MUTED);
            bottom.add(location);
            bottom.add(verticalGap(6));
            JLabel name = label("<html><div style='width:280px'>" + html(spot.name) + "</div></html>",
                    19, Font.BOLD, INK);
            name.setToolTipText(spot.name);
            bottom.add(name);
            bottom.add(verticalGap(5));
            JLabel building = label(shorten(spot.building, 46), 12, Font.PLAIN, MUTED);
            building.setToolTipText(spot.building);
            bottom.add(building);
            bottom.add(verticalGap(12));
            JPanel footer = transparent(new BorderLayout());
            footer.add(spot.recommendationScore != null ?
                    token(spot.recommendationScore + "% match", MINT, GREEN) : crowdBadge(spot.crowd, false),
                    BorderLayout.WEST);
            JButton open = subtleButton("View details  >");
            open.addActionListener(e -> selectSpace(spot));
            footer.add(open, BorderLayout.EAST);
            footer.setAlignmentX(Component.LEFT_ALIGNMENT);
            bottom.add(footer);
            add(bottom, BorderLayout.CENTER);
            MouseAdapter clickable = new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) { selectSpace(spot); }
                @Override public void mouseEntered(MouseEvent e) { setBorderColor(color(0xA3C1B0)); }
                @Override public void mouseExited(MouseEvent e) { setBorderColor(HAIRLINE); }
            };
            addMouseListener(clickable);
            bottom.addMouseListener(clickable);
            location.addMouseListener(clickable);
            name.addMouseListener(clickable);
            building.addMouseListener(clickable);
            footer.addMouseListener(clickable);
        }
    }

    /**
     * Three-photo carousel backed by the local photo catalog. Photographs are
     * loaded off the Swing event-dispatch thread. Arrow clicks only advance
     * images; clicking the image itself opens the corresponding space.
     */
    private final class PhotoCarousel extends JLayeredPane {
        private final SpotDisplay spot;
        private final boolean large;
        private final JComponent canvas;
        private final JButton previous;
        private final JButton next;
        private final SlideCounter counter;
        private List<BufferedImage> photographs = List.of();
        private int current = 0;

        private PhotoCarousel(SpotDisplay spot, boolean large, Runnable onOpen) {
            this.spot = spot;
            this.large = large;
            current = photoPositions.getOrDefault(spot.id, 0);
            setOpaque(false);
            setPreferredSize(new Dimension(large ? 325 : 360, large ? 600 : 174));
            canvas = new JComponent() {
                @Override protected void paintComponent(Graphics graphics) {
                    Graphics2D g = (Graphics2D) graphics.create();
                    quality(g);
                    if (!photographs.isEmpty()) {
                        paintCover(g, photographs.get(current), getWidth(), getHeight());
                    } else {
                        SpaceArtwork illustration = new SpaceArtwork(
                                spot.id + (previewMode ? "-sample-" + current : ""), large);
                        illustration.setSize(getSize());
                        illustration.paint(g);
                        g.setColor(new Color(255, 255, 255, 218));
                        g.fillRoundRect(14, 12, large ? 172 : 155, 25, 13, 13);
                        g.setColor(BLUE);
                        g.setFont(ChupaTheme.font(10, true));
                        g.drawString(previewMode ? "ILLUSTRATIVE PREVIEW" : "PHOTOS COMING SOON", 24, 29);
                    }
                    g.dispose();
                }
            };
            canvas.setOpaque(false);
            if (onOpen != null) {
                canvas.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                canvas.addMouseListener(new MouseAdapter() {
                    @Override public void mouseClicked(MouseEvent e) { onOpen.run(); }
                });
            }
            add(canvas, JLayeredPane.DEFAULT_LAYER);
            previous = new PhotoArrowButton(false);
            next = new PhotoArrowButton(true);
            previous.getAccessibleContext().setAccessibleName("Previous photo for " + spot.name);
            next.getAccessibleContext().setAccessibleName("Next photo for " + spot.name);
            previous.addActionListener(e -> step(-1));
            next.addActionListener(e -> step(1));
            add(previous, JLayeredPane.PALETTE_LAYER);
            add(next, JLayeredPane.PALETTE_LAYER);
            counter = new SlideCounter();
            add(counter, JLayeredPane.PALETTE_LAYER);
            updateNavigation();
            // Async image decoding keeps search and card navigation responsive.
            new SwingWorker<List<BufferedImage>, Void>() {
                @Override protected List<BufferedImage> doInBackground() {
                    return SpotPhotoCatalog.load(spot.id);
                }
                @Override protected void done() {
                    try {
                        photographs = get();
                        current = Math.floorMod(photoPositions.getOrDefault(spot.id, 0),
                                numberOfSlides());
                        updateNavigation();
                        canvas.repaint();
                    } catch (Exception ignored) {
                        // Image failure never prevents browsing the study space.
                    }
                }
            }.execute();
        }

        private int numberOfSlides() {
            return photographs.isEmpty() ? (previewMode ? 3 : 1) : photographs.size();
        }
        private void step(int movement) {
            int total = numberOfSlides();
            if (total <= 1) return;
            current = Math.floorMod(current + movement, total);
            photoPositions.put(spot.id, current);
            updateNavigation();
            canvas.repaint();
        }
        private void updateNavigation() {
            boolean multiple = numberOfSlides() > 1;
            previous.setVisible(multiple);
            next.setVisible(multiple);
            counter.setVisible(multiple);
            counter.setValue((current + 1) + " / " + numberOfSlides());
            canvas.setToolTipText("Photo " + (current + 1) + " of "
                    + numberOfSlides() + " for " + spot.name);
        }
        @Override public void doLayout() {
            int width = getWidth(), height = getHeight();
            canvas.setBounds(0, 0, width, height);
            int arrowSize = large ? 40 : 33;
            previous.setBounds(12, (height - arrowSize) / 2, arrowSize, arrowSize);
            next.setBounds(width - arrowSize - 12, (height - arrowSize) / 2,
                    arrowSize, arrowSize);
            counter.setBounds(width - 75, height - 35, 60, 25);
        }
    }

    /** Scales images to fill cards without stretching their aspect ratio. */
    private static void paintCover(Graphics2D g, BufferedImage image, int width, int height) {
        if (width <= 0 || height <= 0) return;
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        double scale = Math.max(width / (double) image.getWidth(),
                height / (double) image.getHeight());
        int sw = (int) Math.round(width / scale);
        int sh = (int) Math.round(height / scale);
        int x = (image.getWidth() - sw) / 2;
        int y = (image.getHeight() - sh) / 2;
        g.drawImage(image, 0, 0, width, height, x, y, x + sw, y + sh, null);
    }

    private static final class PhotoArrowButton extends JButton {
        private final boolean forward;
        private PhotoArrowButton(boolean forward) {
            this.forward = forward;
            setToolTipText(forward ? "Next photo" : "Previous photo");
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setOpaque(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setFocusPainted(false);
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            quality(g);
            g.setColor(getModel().isRollover() ? Color.WHITE : new Color(255, 255, 255, 225));
            g.fillOval(0, 0, getWidth() - 1, getHeight() - 1);
            g.setColor(BLUE);
            g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            int x = getWidth() / 2 + (forward ? -2 : 2), y = getHeight() / 2;
            if (forward) {
                g.drawLine(x - 2, y - 6, x + 4, y);
                g.drawLine(x + 4, y, x - 2, y + 6);
            } else {
                g.drawLine(x + 2, y - 6, x - 4, y);
                g.drawLine(x - 4, y, x + 2, y + 6);
            }
            g.dispose();
        }
    }

    private static final class SlideCounter extends JComponent {
        private String value = "";
        private void setValue(String value) { this.value = value; repaint(); }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create(); quality(g);
            g.setColor(new Color(25, 38, 56, 185));
            g.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
            g.setFont(ChupaTheme.font(11, true));
            g.setColor(Color.WHITE);
            java.awt.FontMetrics fm = g.getFontMetrics();
            g.drawString(value, (getWidth() - fm.stringWidth(value)) / 2,
                    (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
            g.dispose();
        }
    }

    /** Four distinct, original architectural illustrations (no photo/availability claims). */
    private static final class SpaceArtwork extends JComponent {
        private final String id;
        private final boolean large;
        SpaceArtwork(String id, boolean large) { this.id = id; this.large = large; setOpaque(false); }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create(); quality(g);
            int w = getWidth(), h = getHeight();
            int variant = Math.floorMod(id.hashCode(), 4);
            Color[] base = {color(0xE5EEE9), color(0xEFEAE2), color(0xE5E9EF), color(0xE2EDEB)};
            Color[] accent = {color(0x789D91), color(0xB7A488), color(0x9AA9BF), color(0x7EA7A0)};
            Color[] deep = {color(0x315D4D), color(0x665746), color(0x4A6076), color(0x2D665E)};
            g.setPaint(new GradientPaint(0, 0, base[variant], w, h, color(0xF7F7F1)));
            g.fillRect(0, 0, w, h);
            g.setColor(new Color(255, 255, 255, 88));
            g.fillOval(-w/5, -h/3, w/2, h);
            g.fillOval(w*3/4, h/2, w/3, h);
            // Scale one coherent scene to work in both cards and modal details.
            double scale = Math.min(w / 420.0, h / (large ? 370.0 : 184.0));
            scale = Math.max(scale, 0.5);
            g.translate(w/2.0, h/2.0);
            g.scale(scale, scale);
            int bottom = large ? 135 : 69;
            if (variant == 0) drawLibrary(g, accent[variant], deep[variant], bottom);
            else if (variant == 1) drawLounge(g, accent[variant], deep[variant], bottom);
            else if (variant == 2) drawDesk(g, accent[variant], deep[variant], bottom);
            else drawAtrium(g, accent[variant], deep[variant], bottom);
            g.dispose();
        }
        private static void window(Graphics2D g, int x,int y,int w,int h,Color frame) {
            g.setColor(frame);g.fillRoundRect(x,y,w,h,11,11);
            g.setColor(color(0xEFF5F0));g.fillRoundRect(x+9,y+9,w-18,h-18,7,7);
            g.setColor(color(0xFFFFFF));g.fillRect(x+w/2-3,y+8,6,h-16);
            g.fillRect(x+9,y+h/2-2,w-18,4);
        }
        private static void drawLibrary(Graphics2D g,Color accent,Color deep,int bottom) {
            g.setColor(accent);g.fillRoundRect(-126,-97,252,204,74,74);
            g.setColor(color(0xF8F7F0));g.fillRoundRect(-108,-83,216,184,56,56);
            window(g,-76,-65,152,90,color(0xD4DED5));
            g.setColor(deep);g.fillRoundRect(-73,51,146,11,6,6);
            g.fillRoundRect(-53,59,9,54,4,4);g.fillRoundRect(42,59,9,54,4,4);
            g.setColor(color(0xCC9D72));g.fillRoundRect(-40,38,42,11,2,2);
            g.setColor(color(0x447864));g.fillRoundRect(-7,26,18,24,3,3);
            g.setStroke(new BasicStroke(3));g.drawLine(1,25,19,12);g.drawLine(19,12,19,-2);
        }
        private static void drawLounge(Graphics2D g,Color accent,Color deep,int bottom) {
            g.setColor(accent);g.fillRoundRect(-130,-97,260,204,90,90);
            g.setColor(color(0xF8F6EE));g.fillRoundRect(-111,-77,222,183,75,75);
            g.setColor(color(0xD9CDBB));g.fillOval(-60,-66,122,120);
            // Warm rounded lounge sofa, side table and floor lamp.
            g.setColor(deep);g.fillRoundRect(-92,36,180,55,30,30);
            g.setColor(color(0xD5BA9A));g.fillRoundRect(-81,23,158,41,24,24);
            g.setColor(color(0xE8D8C1));g.fillRoundRect(-73,45,70,20,12,12);
            g.fillRoundRect(6,45,61,20,12,12);
            g.setColor(deep);g.fillRect(-75,85,11,28);g.fillRect(60,85,11,28);
            g.setStroke(new BasicStroke(6f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            g.drawLine(97,-47,97,83);
            g.setColor(color(0xF7E9C5));g.fillArc(64,-56,68,46,0,180);
        }
        private static void drawDesk(Graphics2D g,Color accent,Color deep,int bottom) {
            g.setColor(accent);g.fillRoundRect(-130,-97,260,204,34,34);
            g.setColor(color(0xF7F8F6));g.fillRoundRect(-112,-80,224,170,22,22);
            window(g,-89,-64,177,90,color(0xD1D9E1));
            g.setColor(deep);g.fillRoundRect(-87,55,174,12,5,5);
            g.fillRoundRect(-63,65,10,44,4,4);g.fillRoundRect(52,65,10,44,4,4);
            g.setColor(color(0x718CAA));g.fillRoundRect(-39,23,80,35,6,6);
            g.setColor(color(0xDEE8F0));g.fillRoundRect(-32,29,66,25,4,4);
            g.setColor(color(0xB1C2CF));g.fillRoundRect(-45,57,92,4,2,2);
            g.setColor(color(0xD5A97D));g.fillRoundRect(55,41,23,18,3,3);
        }
        private static void drawAtrium(Graphics2D g,Color accent,Color deep,int bottom) {
            g.setColor(accent);g.fillRoundRect(-134,-97,268,208,100,100);
            g.setColor(color(0xF9F7F0));g.fillRoundRect(-117,-82,234,195,83,83);
            g.setColor(color(0xBED7D1));g.fillRoundRect(-77,-63,154,111,56,56);
            g.setColor(color(0xEEF6F1));g.fillRoundRect(-67,-53,134,100,47,47);
            g.setColor(color(0xFFFFFF));
            g.fillRect(-4,-52,8,96);g.fillRect(-66,-3,132,6);
            // Public study bench, planter and botanical detail.
            g.setColor(deep);g.fillRoundRect(-93,68,188,14,7,7);
            g.fillRoundRect(-66,78,10,35,5,5);g.fillRoundRect(58,78,10,35,5,5);
            g.setColor(color(0xC5AB87));g.fillRoundRect(-21,48,47,20,6,6);
            g.setColor(color(0x4F846D));
            g.fillOval(30,26,25,34);g.fillOval(48,14,29,43);g.fillOval(62,33,27,26);
        }
    }
    /** Official CHUPA pin logo, with a vector fallback if assets aren't installed. */
    private static final class BrandMark extends JComponent {
        private static final Image PIN = loadPin();
        private BrandMark(){setPreferredSize(new Dimension(36, 46));}
        private static Image loadPin() {
            try (InputStream stream = ChupaSwingView.class.getResourceAsStream(
                    "/chupa/branding/pin.png")) {
                if (stream != null) return ImageIO.read(stream);
            } catch (Exception ignored) { }
            Path location = Path.of("src", "main", "resources", "chupa", "branding", "pin.png");
            try { if (Files.isRegularFile(location)) return ImageIO.read(location.toFile()); }
            catch (Exception ignored) { }
            return null;
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g=(Graphics2D) graphics.create();quality(g);
            if (PIN != null) {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.drawImage(PIN, 0, 0, getWidth(), getHeight(), null);
            } else {
                g.setColor(BLUE); g.fillOval(4, 1, getWidth()-8, getHeight()-16);
                Path2D point=new Path2D.Double();
                point.moveTo(5, getHeight()-21); point.lineTo(getWidth()/2., getHeight()-1);
                point.lineTo(getWidth()-5, getHeight()-21); point.closePath(); g.fill(point);
                g.setColor(Color.WHITE);g.fillOval(10, 8, getWidth()-20, getWidth()-20);
                g.setColor(BLUE);g.fillRoundRect(15, 17, getWidth()-30, 6, 2, 2);
            }
            g.dispose();
        }
    }
    private static final class IntroArt extends JComponent {
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g=(Graphics2D) graphics.create(); quality(g);
            int w=getWidth(), h=getHeight();
            g.setColor(color(0xE6F0FC));
            g.fillOval(w-294, 16, 240, 218);
            g.setColor(color(0xF3F7FD));
            g.fillOval(w-195, 53, 182, 182);
            int lw=123, lh=164;
            g.translate(w-218, 9);
            if (BrandMark.PIN != null) {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.drawImage(BrandMark.PIN, 0, 0, lw, lh, null);
            } else {
                BrandMark mark=new BrandMark();mark.setSize(lw,lh);mark.paint(g);
            }
            g.dispose();
        }
    }
    private static final class SearchMark extends JComponent {
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g=(Graphics2D)graphics.create();quality(g);
            g.setColor(color(0x74847B));g.setStroke(new BasicStroke(2f));
            g.drawOval(3,2,12,12);g.drawLine(14,14,21,21);g.dispose();
        }
    }
    private static final class PlaceholderSearch extends JTextField {
        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (getText().isEmpty() && !isFocusOwner()) {
                Graphics2D gg=(Graphics2D)g.create(); quality(gg);
                gg.setColor(color(0x87948B));gg.setFont(getFont());
                java.awt.FontMetrics fm=gg.getFontMetrics();
                gg.drawString("Search a building or study space", 2,
                        (getHeight()-fm.getHeight())/2+fm.getAscent());
                gg.dispose();
            }
        }
    }
    private static final class FilterToggle extends JToggleButton {
        FilterToggle(String text) {
            super(text);
            setFont(ChupaTheme.font(12, true));
            setFocusPainted(false);setContentAreaFilled(false);setBorderPainted(false);
            setPreferredSize(new Dimension(getFontMetrics(getFont()).stringWidth(text)+47,31));
            setMargin(new Insets(6,10,6,10));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g=(Graphics2D)graphics.create();quality(g);
            g.setColor(isSelected()?GREEN:color(0xF0F4EF));
            g.fillRoundRect(0,0,getWidth()-1,getHeight()-1,16,16);
            setForeground(isSelected()?WHITE:SOFT_INK);
            g.dispose();super.paintComponent(graphics);
        }
    }
    private static JComponent token(String text, Color bg, Color fg) {
        ChupaTheme.RoundedPanel pill=new ChupaTheme.RoundedPanel(bg,null,17);
        pill.setLayout(new BorderLayout());
        pill.setBorder(BorderFactory.createEmptyBorder(6,10,6,10));
        pill.add(label(text,11,Font.BOLD,fg));
        return pill;
    }
    private static JComponent crowdBadge(SpotDisplay.Crowd crowd, boolean detailed) {
        String word;
        Color bg;
        Color fg;
        switch(crowd) {
            case LOW: word="Low crowding";bg=color(0xE3F3E7);fg=color(0x257B52);break;
            case MODERATE: word="Moderate crowding";bg=color(0xF9F0DF);fg=color(0xA26A23);break;
            case HIGH:word="High crowding";bg=color(0xFAE9E6);fg=color(0xAE604C);break;
            default:word=detailed?"Crowding information unavailable":"Not reported";
                    bg=color(0xEFF1EF);fg=MUTED;
        }
        return token(word,bg,fg);
    }
    private static JLabel smallHeading(String text) { return label(text,11,Font.BOLD,GREEN); }
    private static JLabel label(String value,int size,int weight,Color color) {
        JLabel j=new JLabel(value);
        j.setFont(ChupaTheme.font(size, weight == Font.BOLD));
        j.setForeground(color);
        j.setOpaque(false);
        j.setAlignmentX(Component.LEFT_ALIGNMENT);
        return j;
    }
    private static JButton outlineButton(String title) {
        return new RoundedButton(title, WHITE, INK, HAIRLINE);
    }
    private static JButton solidButton(String title,boolean colored) {
        return new RoundedButton(title,
                colored ? GREEN : color(0xEEF4EE), colored ? WHITE : GREEN, null);
    }
    private static final class RoundedButton extends JButton {
        private final Color fill, line;
        RoundedButton(String title, Color fill, Color ink, Color line) {
            super(title);
            this.fill = fill; this.line = line;
            setFont(ChupaTheme.font(12, true));
            setForeground(ink);
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setBorder(BorderFactory.createEmptyBorder(11, 18, 11, 18));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }
        @Override protected void paintComponent(Graphics gr) {
            Graphics2D g = (Graphics2D) gr.create(); quality(g);
            Color bg = getModel().isRollover() ? (line == null ? fill.brighter() : color(0xF5F8F4)) : fill;
            g.setColor(bg);
            g.fillRoundRect(0, 0, getWidth()-1, getHeight()-1, 15, 15);
            if (line != null) {
                g.setColor(line);
                g.drawRoundRect(0, 0, getWidth()-1, getHeight()-1, 15, 15);
            }
            g.dispose();
            super.paintComponent(gr);
        }
    }
    private static void softenScrollBar(JScrollPane pane) {
        javax.swing.JScrollBar bar = pane.getVerticalScrollBar();
        bar.setPreferredSize(new Dimension(8, 0));
        bar.setUI(new javax.swing.plaf.basic.BasicScrollBarUI() {
            @Override protected void configureScrollBarColors() {
                thumbColor = color(0xCBD8CE);
                trackColor = PAPER;
            }
            @Override protected JButton createDecreaseButton(int orientation) { return invisibleArrow(); }
            @Override protected JButton createIncreaseButton(int orientation) { return invisibleArrow(); }
            private JButton invisibleArrow() {
                JButton b = new JButton();
                b.setPreferredSize(new Dimension(0,0));
                b.setMinimumSize(new Dimension(0,0));
                b.setMaximumSize(new Dimension(0,0));
                return b;
            }
            @Override protected void paintThumb(Graphics gr, JComponent c, Rectangle r) {
                Graphics2D g = (Graphics2D) gr.create(); quality(g);
                g.setColor(color(0xC4D2C7));
                g.fillRoundRect(r.x+1,r.y,r.width-2,r.height,7,7);
                g.dispose();
            }
        });
    }
    private static JButton subtleButton(String title) {
        JButton b=new JButton(title);
        b.setFont(ChupaTheme.font(12,true));
        b.setForeground(GREEN);b.setOpaque(false);
        b.setContentAreaFilled(false);b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setMargin(new Insets(0,0,0,0));
        return b;
    }
    private static JPanel transparent() {
        JPanel p=new JPanel();p.setOpaque(false);return p;
    }
    private static JPanel transparent(java.awt.LayoutManager layout) {
        JPanel p=transparent();p.setLayout(layout);return p;
    }
    private static Color color(int rgb){return new Color(rgb);}
    private static Component verticalGap(int y){return Box.createRigidArea(new Dimension(0,y));}
    private static String shorten(String input,int length){return input.length()>length?input.substring(0,length-1)+"…":input;}
    private static String html(String s){return s.replace("&","&amp;").replace("<","&lt;")
            .replace(">","&gt;").replace("\"","&quot;");}
    private static void quality(Graphics2D g){
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }
    private static void onUi(Runnable r){if(SwingUtilities.isEventDispatchThread())r.run();else SwingUtilities.invokeLater(r);}
    private static final class WidthTrackingPanel extends JPanel implements javax.swing.Scrollable {
        @Override public Dimension getPreferredScrollableViewportSize(){return getPreferredSize();}
        @Override public int getScrollableUnitIncrement(Rectangle r,int o,int d){return 27;}
        @Override public int getScrollableBlockIncrement(Rectangle r,int o,int d){return 260;}
        @Override public boolean getScrollableTracksViewportWidth(){return true;}
        @Override public boolean getScrollableTracksViewportHeight(){return false;}
    }
}
