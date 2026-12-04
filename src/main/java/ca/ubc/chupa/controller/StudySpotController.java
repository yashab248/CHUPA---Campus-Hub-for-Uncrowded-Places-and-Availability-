
package ca.ubc.chupa.controller;

import ca.ubc.chupa.model.SearchCriteria;
import ca.ubc.chupa.model.StudySpot;
import ca.ubc.chupa.model.StudySpotFilter;
import ca.ubc.chupa.view.StudySpotView;

import javax.swing.SwingUtilities;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Coordinates user interactions, study-space data,
 * filtering, and view updates.
 *
 * This controller resides on the client.
 */
public final class StudySpotController {

    private final StudySpotApiClient api;
    private final StudySpotFilter filter;
    private final StudySpotView view;

    private final Object stateLock = new Object();

    // Cached study spaces retrieved from the server.
    private List<StudySpot> cachedSpots = List.of();

    // Currently selected search criteria.
    private SearchCriteria currentCriteria = null;

    // Whether the catalog has been loaded successfully.
    private boolean catalogLoaded = false;

    /**
     * Creates a controller with its required dependencies.
     *
     * Pre:
     * - api != null.
     * - filter != null.
     * - view != null.
     *
     * Post:
     * - Stores the provided dependencies.
     * - Initializes an empty study-space cache.
     */
    public StudySpotController(
            StudySpotApiClient api,
            StudySpotFilter filter,
            StudySpotView view) {

        this.api = Objects.requireNonNull(api, "API cannot be null");
        this.filter = Objects.requireNonNull(filter, "Filter cannot be null");
        this.view = Objects.requireNonNull(view, "View cannot be null");
    }

    /**
     * Retrieves study-space data from the server.
     *
     * Post:
     * - Fetches the catalog.
     * - Caches a snapshot of the retrieved data.
     * - Applies the current search criteria.
     * - Updates the view with results or no-results state.
     * - Displays an error if retrieval fails.
     *
     * Called on a background thread by ChupaDesktopApp.
     */
    public void onRefresh() {

        try {
            List<StudySpot> spots = api.fetchAll();

            synchronized (stateLock) {
                cachedSpots = List.copyOf(spots);
                catalogLoaded = true;
            }

            updateResults();

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();

            showErrorOnEdt(
                    "The request was interrupted. Please try again."
            );

        } catch (IOException e) {
            showErrorOnEdt(
                    "Unable to connect to the server: " + e.getMessage()
            );
        }
    }

    /**
     * Updates displayed results using search criteria.
     *
     * Pre:
     * - criteria != null.
     *
     * Post:
     * - Stores the selected criteria.
     * - Filters the cached catalog.
     * - Displays matching results or no-results state.
     * - Does not modify the cached catalog.
     *
     * Criteria can also be saved while the catalog is loading.
     */
    public void onSearchChanged(SearchCriteria criteria) {

        Objects.requireNonNull(
                criteria, "Search criteria cannot be null"
        );

        synchronized (stateLock) {
            currentCriteria = criteria;
        }

        updateResults();
    }

    /**
     * Handles selection of an individual study space.
     *
     * Pre:
     * - id != null and is not blank.
     *
     * Post:
     * - Retrieves the selected space from the server.
     * - Displays details if the space exists.
     * - Otherwise displays an appropriate error.
     *
     * Called on a background thread by ChupaDesktopApp.
     */
    public void onSpaceSelected(String id) {

        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException(
                    "Study-space ID cannot be blank"
            );
        }

        try {
            Optional<StudySpot> result = api.fetchById(id);

            if (result.isPresent()) {

                StudySpot selectedSpot = result.get();

                runOnEdt(() -> view.showDetails(selectedSpot));

            } else {

                showErrorOnEdt(
                        "The selected study space could not be found."
                );
            }

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();

            showErrorOnEdt(
                    "The request was interrupted. Please try again."
            );

        } catch (IOException e) {
            showErrorOnEdt(
                    "Unable to load study-space details: "
                            + e.getMessage()
            );
        }
    }

    /**
     * Applies the current search preferences and updates the UI.
     *
     * Filtering uses StudySpotFilter rather than duplicating
     * the search algorithm inside this controller.
     */
    private void updateResults() {

        runOnEdt(() -> {

            List<StudySpot> spots;
            SearchCriteria criteria;

            synchronized (stateLock) {

                if (!catalogLoaded) {
                    return;
                }

                spots = cachedSpots;
                criteria = currentCriteria;
            }

            try {

                List<StudySpot> results;

                if (criteria == null) {
                    results = spots;
                } else {
                    results = filter.filter(spots, criteria);
                }

                if (results.isEmpty()) {
                    view.showNoMatches();
                } else {
                    view.showResults(results);
                }

            } catch (RuntimeException e) {

                view.showError(
                        "Unable to filter study spaces: "
                                + e.getMessage()
                );
            }
        });
    }

    /**
     * Displays an error safely on the Swing event thread.
     */
    private void showErrorOnEdt(String message) {
        runOnEdt(() -> view.showError(message));
    }

    /**
     * Ensures all Swing view updates occur on the
     * Event Dispatch Thread (EDT).
     */
    private void runOnEdt(Runnable action) {

        if (SwingUtilities.isEventDispatchThread()) {
            action.run();
        } else {
            SwingUtilities.invokeLater(action);
        }
    }
}
