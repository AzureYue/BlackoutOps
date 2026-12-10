package blackoutops;

/**
 * Concrete subclass of CrisisIncident representing a cyberattack, ransomware event,
 * or cloud/portal disruption affecting a community facility.
 */
public class CyberDisruption extends CrisisIncident {

    private String affectedSystem;
    private boolean suspectedBreach;

    public CyberDisruption() {
        super();
        this.affectedSystem = "Unknown System";
        this.suspectedBreach = false;
    }

    public CyberDisruption(String incId, String facilityName, String timestamp, String description,
                           String status, int baseSeverity, String containmentNote,
                           String affectedSystem, boolean suspectedBreach) {
        super(incId, facilityName, timestamp, description, status, baseSeverity, containmentNote);
        this.affectedSystem = (affectedSystem == null || affectedSystem.trim().isEmpty())
                ? "Unknown System" : affectedSystem;
        this.suspectedBreach = suspectedBreach;
    }

    public CyberDisruption(CyberDisruption other) {
        super(other);
        if (other != null) {
            this.affectedSystem = other.affectedSystem;
            this.suspectedBreach = other.suspectedBreach;
        } else {
            this.affectedSystem = "Unknown System";
            this.suspectedBreach = false;
        }
    }

    public String getAffectedSystem() {
        return this.affectedSystem;
    }

    public void setAffectedSystem(String affectedSystem) {
        this.affectedSystem = affectedSystem;
    }

    public boolean isSuspectedBreach() {
        return this.suspectedBreach;
    }

    public void setSuspectedBreach(boolean suspectedBreach) {
        this.suspectedBreach = suspectedBreach;
    }

    @Override
    public String getCategoryCode() {
        return "CYBER";
    }

    /**
     * Pure urgency calculation with no hidden status mutation.
     * Contained incidents always score 0 so active emergencies stay prioritized above them.
     */
    @Override
    public int computeUrgencyScore() {
        if ("CONTAINED".equals(this.status)) {
            return 0;
        }
        int score = this.baseSeverity * 15 + (this.suspectedBreach ? 30 : 0);
        if (this.suspectedBreach && score < 90) {
            score = 90;
        }
        if ("CRITICAL".equals(this.status) && score < 85) {
            score = 85;
        }
        if (score > 100) {
            score = 100;
        }
        return score;
    }

    @Override
    public String getFallbackSOP() {
        return "1. ISOLATE: Unplug Ethernet and disable Wi-Fi on affected desk terminals ("
                + this.affectedSystem + ") immediately.\n"
                + "2. PRESERVE: Do NOT reboot infected machines; record visible ransom or error codes locally.\n"
                + "3. CONTINUITY: Switch intake to local manual token tracking and alert NACSA/IT CERT once comms restore.";
    }

    @Override
    public String toTxtRow() {
        return "CYBER" + SEP + this.incId + SEP + this.facilityName + SEP + this.timestamp + SEP
                + this.description + SEP + this.status + SEP + this.baseSeverity + SEP
                + this.containmentNote + SEP + this.affectedSystem + SEP + this.suspectedBreach;
    }
}
