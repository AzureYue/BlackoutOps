package blackoutops;

/**
 * Abstract parent class representing a community crisis or outage incident.
 * Implements Persistable for .txt serialization and Comparable for Binary Search ordering.
 */
public abstract class CrisisIncident implements Persistable, Comparable<CrisisIncident> {

    protected String incId;
    protected String facilityName;
    protected String timestamp;
    protected String description;
    protected String status;
    protected int baseSeverity;
    protected String containmentNote;

    public CrisisIncident() {
        this.incId = "INC000";
        this.facilityName = "Unknown Facility";
        this.timestamp = "2026-01-01 00:00";
        this.description = "No description provided";
        this.status = "OPEN";
        this.baseSeverity = 1;
        this.containmentNote = "";
    }

    public CrisisIncident(String incId, String facilityName, String timestamp, String description,
                          String status, int baseSeverity, String containmentNote) {
        this.incId = incId;
        this.facilityName = facilityName;
        this.timestamp = timestamp;
        this.description = description;
        this.status = (status == null || status.trim().isEmpty()) ? "OPEN" : status.trim().toUpperCase();
        this.baseSeverity = (baseSeverity < 1) ? 1 : ((baseSeverity > 5) ? 5 : baseSeverity);
        this.containmentNote = (containmentNote == null) ? "" : containmentNote;
    }

    public CrisisIncident(CrisisIncident other) {
        if (other == null) {
            this.incId = "INC000";
            this.facilityName = "Unknown Facility";
            this.timestamp = "2026-01-01 00:00";
            this.description = "";
            this.status = "OPEN";
            this.baseSeverity = 1;
            this.containmentNote = "";
        } else {
            this.incId = other.incId;
            this.facilityName = other.facilityName;
            this.timestamp = other.timestamp;
            this.description = other.description;
            this.status = other.status;
            this.baseSeverity = other.baseSeverity;
            this.containmentNote = other.containmentNote;
        }
    }

    public String getIncId() {
        return this.incId;
    }

    public void setIncId(String incId) {
        this.incId = incId;
    }

    public String getFacilityName() {
        return this.facilityName;
    }

    public void setFacilityName(String facilityName) {
        this.facilityName = facilityName;
    }

    public String getTimestamp() {
        return this.timestamp;
    }

    public void setTimestamp(String timestamp) {
        this.timestamp = timestamp;
    }

    public String getDescription() {
        return this.description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getStatus() {
        return this.status;
    }

    public void setStatus(String status) {
        if (status != null) {
            String norm = status.trim().toUpperCase();
            if (norm.equals("OPEN") || norm.equals("CRITICAL") || norm.equals("CONTAINED")) {
                this.status = norm;
            }
        }
    }

    public int getBaseSeverity() {
        return this.baseSeverity;
    }

    public void setBaseSeverity(int baseSeverity) {
        this.baseSeverity = (baseSeverity < 1) ? 1 : ((baseSeverity > 5) ? 5 : baseSeverity);
    }

    public String getContainmentNote() {
        return this.containmentNote;
    }

    public void setContainmentNote(String containmentNote) {
        this.containmentNote = (containmentNote == null) ? "" : containmentNote;
    }

    public abstract int computeUrgencyScore();

    public abstract String getCategoryCode();

    public abstract String getFallbackSOP();

    @Override
    public int compareTo(CrisisIncident other) {
        if (other == null || other.incId == null) {
            return 1;
        }
        return this.incId.compareToIgnoreCase(other.incId);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || !(obj instanceof CrisisIncident)) {
            return false;
        }
        CrisisIncident other = (CrisisIncident) obj;
        return this.incId != null && this.incId.equalsIgnoreCase(other.incId);
    }

    @Override
    public String toString() {
        return "[" + getCategoryCode() + "] " + this.incId + " | " + this.facilityName
                + " | Status: " + this.status + " | Urgency: " + computeUrgencyScore();
    }
}
