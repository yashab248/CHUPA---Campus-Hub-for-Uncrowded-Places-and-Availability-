package ca.ubc.chupa.model;

/**
 * Thrown when an operation refers to a study-space identifier that does not exist.
 * The server should translate this into HTTP 404.
 */
public class UnknownStudySpotException extends IllegalArgumentException {

    private static final long serialVersionUID = 1L;

    public UnknownStudySpotException(String spotId) {
        super("No study space with id '" + spotId + "'");
    }
}
