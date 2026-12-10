package blackoutops;

/**
 * Concrete subclass of CrisisIncident representing a power grid trip,
 * UPS failure, flood-induced fiber cut, or ISP blackout.
 */
public class UtilityBlackout extends CrisisIncident {

    private int backupPowerMinutes;
    private int peopleAffected;

    public UtilityBlackout() {
        super();
        this.backupPowerMinutes = 60;
        this.peopleAffected = 10;
    }

    public UtilityBlackout(String incId, String facilityName, String timestamp, String description,
                           String status, int baseSeverity, String containmentNote,
                           int backupPowerMinutes, int peopleAffected) {
        super(incId, facilityName, timestamp, description, status, baseSeverity, containmentNote);
        this.backupPowerMinutes = (backupPowerMinutes < 0) ? 0 : backupPowerMinutes;
        this.peopleAffected = (peopleAffected < 0) ? 0 : peopleAffected;
    }

    public UtilityBlackout(UtilityBlackout other) {
        super(other);
        if (other != null) {
            this.backupPowerMinutes = other.backupPowerMinutes;
            this.peopleAffected = other.peopleAffected;
        } else {
            this.backupPowerMinutes = 60;
            this.peopleAffected = 10;
        }
    }

    public int getBackupPowerMinutes() {
        return this.backupPowerMinutes;
    }

    public void setBackupPowerMinutes(int backupPowerMinutes) {
        this.backupPowerMinutes = (backupPowerMinutes < 0) ? 0 : backupPowerMinutes;
    }

    public int getPeopleAffected() {
        return this.peopleAffected;
    }

    public void setPeopleAffected(int peopleAffected) {
        this.peopleAffected = (peopleAffected < 0) ? 0 : peopleAffected;
    }

    @Override
    public String getCategoryCode() {
        return "UTILITY";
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
        int backupBonus = (this.backupPowerMinutes < 30) ? 35 : (this.backupPowerMinutes < 60 ? 15 : 0);
        int crowdBonus = (this.peopleAffected >= 50) ? 15 : 5;
        int score = this.baseSeverity * 14 + backupBonus + crowdBonus;
        if (this.backupPowerMinutes < 30 && score < 92) {
            score = 92;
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
        return "1. LIFE-SAFETY: Prioritize cold-chain storage (vaccines/insulin) and emergency lighting immediately ("
                + this.backupPowerMinutes + " min backup left).\n"
                + "2. POWER-SHED: Shut down non-essential desktops; keep only 1 battery laptop active for continuity.\n"
                + "3. DISPATCH: Issue sequential manual tokens for " + this.peopleAffected
                + " affected citizens and request generator refuel.";
    }

    @Override
    public String toTxtRow() {
        return "UTILITY" + SEP + this.incId + SEP + this.facilityName + SEP + this.timestamp + SEP
                + this.description + SEP + this.status + SEP + this.baseSeverity + SEP
                + this.containmentNote + SEP + this.backupPowerMinutes + SEP + this.peopleAffected;
    }
}
