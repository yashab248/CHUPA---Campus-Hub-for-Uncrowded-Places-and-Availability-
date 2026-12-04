package ca.ubc.chupa.view;

import org.junit.jupiter.api.Test;
import javax.swing.JLabel;
import javax.swing.JButton;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.jupiter.api.Assertions.*;

/** UI contract tests avoid opening windows so CI can run headlessly. */
class ChupaSwingViewTest {
    @Test void noMatchUsesRequiredText() throws Exception {
        ChupaSwingView view = new ChupaSwingView();
        SwingUtilities.invokeAndWait(view::showNoMatches);
        assertTrue(containsLabel(view, "No study spaces match your search."));
    }
    @Test void unknownCrowdingIsNotRepresentedAsLive() throws Exception {
        ChupaSwingView view = new ChupaSwingView();
        SwingUtilities.invokeAndWait(() -> view.showPreviewResults(List.of(
                SpotDisplay.builder("a","Sample Room","Sample Building")
                        .crowd(SpotDisplay.Crowd.UNKNOWN).build())));
        assertTrue(containsLabel(view,"Not reported"));
        assertFalse(containsLabel(view,"OPENING HOURS"),
                "Details should be progressive, not shown on the discovery page");
    }
    @Test void optionalFieldsDoNotBreakCoreCatalog() throws Exception {
        ChupaSwingView view = new ChupaSwingView();
        SwingUtilities.invokeAndWait(() -> view.showPreviewResults(List.of(
                SpotDisplay.builder("a","Sample Room","Sample Building").build())));
        assertTrue(containsLabel(view,"Sample Room"));
    }
    @Test void filterStateStartsEmpty() {
        ChupaSwingView view = new ChupaSwingView();
        assertTrue(view.getFilters().isBlank());
    }
    private static boolean containsLabel(Component component,String text) {
        if (component instanceof JLabel && ((JLabel) component).getText().contains(text)) return true;
        if (component instanceof Container) {
            for (Component child: ((Container) component).getComponents()) {
                if (containsLabel(child,text)) return true;
            }
        }
        return false;
    }
}
