package blackoutops;

import java.util.Scanner;

/**
 * Abstract parent class representing an authorized BlackoutOps staff member
 * (either a frontline DutyResponder or a coordinating CrisisCommander).
 */
public abstract class Operator implements Persistable {

    protected String staffId;
    protected String name;
    protected String facilityStation;
    protected String role;

    public Operator() {
        this.staffId = "OP00";
        this.name = "Unknown Staff";
        this.facilityStation = "Unassigned";
        this.role = "RESPONDER";
    }

    public Operator(String staffId, String name, String facilityStation, String role) {
        this.staffId = staffId;
        this.name = name;
        this.facilityStation = facilityStation;
        this.role = role;
    }

    public String getStaffId() {
        return this.staffId;
    }

    public void setStaffId(String staffId) {
        this.staffId = staffId;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getFacilityStation() {
        return this.facilityStation;
    }

    public void setFacilityStation(String facilityStation) {
        this.facilityStation = facilityStation;
    }

    public String getRole() {
        return this.role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    /**
     * Launches the role-specific interactive console menu.
     *
     * Precondition: sc, mgr, and ai are non-null.
     * Postcondition: Executes menu operations until the operator logs out.
     */
    public abstract void launchConsole(Scanner sc, ContinuityManager mgr, AIHelper ai);

    @Override
    public String toString() {
        return "[" + this.role + "] " + this.staffId + " - " + this.name + " (" + this.facilityStation + ")";
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || !(obj instanceof Operator)) {
            return false;
        }
        Operator other = (Operator) obj;
        return this.staffId != null && this.staffId.equalsIgnoreCase(other.staffId);
    }
}
