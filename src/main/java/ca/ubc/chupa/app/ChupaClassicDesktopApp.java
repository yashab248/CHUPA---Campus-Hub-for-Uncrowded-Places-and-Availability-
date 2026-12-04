package ca.ubc.chupa.app;

import ca.ubc.chupa.controller.StudySpotApiClient;
import ca.ubc.chupa.controller.StudySpotController;
import ca.ubc.chupa.model.SearchCriteria;
import ca.ubc.chupa.model.StudySpot;
import ca.ubc.chupa.model.StudySpotFilter;
import ca.ubc.chupa.processing.Amenity;
import ca.ubc.chupa.processing.RecommendationRequest;
import ca.ubc.chupa.processing.ScoreWeights;
import ca.ubc.chupa.view.ChupaSwingView;
import ca.ubc.chupa.view.FocusAnswers;
import ca.ubc.chupa.view.SpotDisplay;
import ca.ubc.chupa.view.StudySpotPresentationMapper;

import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;

/**
 * Production frontend wiring. All study-space data, scores and occupancy writes
 * come from the HTTP server; the Swing view neither reads server files nor
 * computes its own recommendation scores.
 *
 * Compatible with Mason's SearchCriteria/StudySpotFilter and Jack's
 * StudySpotController/StudySpotApiClient contracts.
 */
public final class ChupaClassicDesktopApp {

    private ChupaClassicDesktopApp() { }

    public static void main(String[] args) {
        String serverUrl = args.length > 0 ? args[0] : "http://localhost:8080";
        SwingUtilities.invokeLater(() -> {
            ChupaSwingView view = new ChupaSwingView();
            view.setCampusServerUrl(serverUrl);
            JFrame frame = new JFrame("CHUPA — Find your focus");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setContentPane(view);
            frame.setSize(1510, 940);
            frame.setMinimumSize(new java.awt.Dimension(850, 650));
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);

            final StudySpotApiClient api;
            final StudySpotController controller;
            try {
                api = new StudySpotApiClient(URI.create(serverUrl));
                controller = new StudySpotController(api, new StudySpotFilter(), view);
            } catch (RuntimeException ex) {
                view.showError("Unable to initialize CHUPA: " + message(ex));
                return;
            }

            // Search uses Mason's model and filter through the controller.
            view.setSearchListener(filters -> {
                try {
                    controller.onSearchChanged(new SearchCriteria(
                            filters.getQuery(),
                            filters.isIndividualOnly(),
                            filters.isGroupOnly(),
                            filters.isOutletsOnly()));
                } catch (RuntimeException ex) {
                    view.showError("Search failed: " + message(ex));
                }
            });
            view.setSelectionListener(id -> async(() -> controller.onSpaceSelected(id), view));
            view.setRefreshListener(() -> {
                view.setLoading(true);
                async(controller::onRefresh, view);
            });

            // Find My Spot: preferences -> HTTP recommendation endpoint -> real backend scores.
            view.setFocusListener(answers -> {
                RecommendationRequest request;
                try {
                    request = fromQuiz(answers);
                } catch (RuntimeException ex) {
                    view.showError("Invalid study preferences: " + message(ex));
                    return;
                }
                view.setLoading(true);
                async(() -> {
                    try {
                        List<StudySpotApiClient.RankedSpot> ranked =
                                api.fetchRecommendations(request);
                        List<SpotDisplay> output = new ArrayList<>();
                        for (StudySpotApiClient.RankedSpot result : ranked) {
                            output.add(toSpotDisplay(result));
                        }
                        if (output.isEmpty()) {
                            view.showNoMatches();
                        } else {
                            view.showRecommendations(output);
                        }
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                        view.showError("Recommendations were interrupted.");
                    } catch (IOException ex) {
                        view.showError("Unable to load recommendations: " + message(ex));
                    }
                }, view);
            });

            // Optional write feature: only succeeds if the running backend supports it.
            view.setOccupancyReportListener((spotId, level) -> async(() -> {
                try {
                    api.submitOccupancy(spotId, StudySpot.Crowding.valueOf(level.name()));
                    SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(
                            frame,
                            "Report received. CHUPA will use recent reports when estimating crowding.",
                            "Thanks for helping", JOptionPane.INFORMATION_MESSAGE));
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    showReportError(frame, "Submission interrupted.");
                } catch (IOException | RuntimeException ex) {
                    showReportError(frame, "Unable to submit the occupancy report: " + message(ex));
                }
            }, view));

            // No review listener: no production review endpoint is defined in this server.
            view.setLoading(true);
            async(controller::onRefresh, view);
        });
    }

    /** Maps only those quiz answers that current backend data can evaluate. */
    static RecommendationRequest fromQuiz(FocusAnswers a) {
        if (a == null) throw new IllegalArgumentException("Quiz answers are required");
        RecommendationRequest.Builder b = RecommendationRequest.builder().limit(16);
        if (a.individualRequired()) b.require(Amenity.INDIVIDUAL_STUDY);
        if (a.groupRequired()) b.require(Amenity.GROUP_STUDY);
        if (a.outletsRequired()) b.require(Amenity.CHARGING_OUTLETS);
        else if (a.choice(2) == 1) b.prefer(Amenity.CHARGING_OUTLETS);

        // "What are you working on?" gives an amenity preference, not a hard constraint.
        if (a.choice(6) == 0) b.prefer(Amenity.INDIVIDUAL_STUDY);
        else if (a.choice(6) == 1) b.prefer(Amenity.GROUP_STUDY);

        double quiet = 0.30, crowd = 0.30, distance = 0.20, amenities = 0.20;
        if (a.choice(1) == 0) quiet += 0.40;
        else if (a.choice(1) == 1) quiet += 0.15;
        if (a.choice(3) == 0) crowd += 0.40;
        else if (a.choice(3) == 1) crowd += 0.15;

        // Explicit priority selected in question 8 (zero-based index 7).
        switch (a.choice(7)) {
            case 0: quiet += 0.75; break;
            case 1: crowd += 0.75; break;
            case 2: amenities += 0.75; break;
            default: throw new IllegalArgumentException("Unsupported priority");
        }
        b.weights(ScoreWeights.of(quiet, crowd, distance, amenities));
        // Atmosphere, duration, novelty and the final feeling cannot be inferred
        // from the current dataset, and are deliberately not used to assign scores.
        // Distance is not scored without a user-selected origin (as documented by the engine).
        return b.build();
    }

    private static SpotDisplay toSpotDisplay(StudySpotApiClient.RankedSpot r) {
        StudySpot spot = r.spot();
        SpotDisplay.Builder b = StudySpotPresentationMapper.fromModel(spot).toBuilder()
                .recommendationScore((int) Math.max(0, Math.min(100, Math.round(r.score()))))
                .sourceLabel("Backend ranking; crowd estimates depend on available reports");
        if (spot.hasLocation()) b.coordinates(spot.getLatitude(), spot.getLongitude());
        if (r.distanceMeters() != null) b.distanceKm(r.distanceMeters() / 1000.0);
        return b.build();
    }

    private static void showReportError(JFrame frame, String text) {
        SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(
                frame, text, "Report not submitted", JOptionPane.WARNING_MESSAGE));
    }

    private static String message(Throwable ex) {
        String detail = ex.getMessage();
        return detail == null || detail.isBlank() ? ex.getClass().getSimpleName() : detail;
    }

    private static void async(Runnable task, ChupaSwingView view) {
        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() {
                try {
                    task.run();
                } catch (RuntimeException ex) {
                    view.showError("Unable to complete request: " + message(ex));
                }
                return null;
            }
        }.execute();
    }
}
