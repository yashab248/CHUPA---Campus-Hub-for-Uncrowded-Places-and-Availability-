package ca.ubc.chupa.processing;

import ca.ubc.chupa.model.StudySpot;

/** A study-space feature a student can require or prefer when asking for recommendations. */
public enum Amenity {
    CHARGING_OUTLETS, INDIVIDUAL_STUDY, GROUP_STUDY, ACCESSIBLE_ENTRY;

    /** @return true if the study space, as recorded, provides this amenity */
    public boolean isProvidedBy(StudySpot spot) {
        switch (this) {
            case CHARGING_OUTLETS: return spot.hasChargingOutlets();
            case INDIVIDUAL_STUDY: return spot.supportsIndividualStudy();
            case GROUP_STUDY: return spot.supportsGroupStudy();
            case ACCESSIBLE_ENTRY: return spot.isAccessibleEntry();
            default: throw new AssertionError(this);
        }
    }
}
