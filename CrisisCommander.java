package blackoutops;

import java.util.Scanner;

/**
 * Concrete subclass of Operator representing a Crisis Coordinator / Commander
 * with authority to view shift analytics, escalate/contain incidents, archive
 * contained tickets, export handover reports, and audit AI logs.
 */
public class CrisisCommander extends Operator {

    private int clearanceLevel;

    public CrisisCommander() {
        super("CM00", "Crisis Commander", "Regional Crisis HQ", "COMMANDER");
        this.clearanceLevel = 2;
    }

    public CrisisCommander(String staffId, String name, String facilityStation, int clearanceLevel) {
        super(staffId, name, facilityStation, "COMMANDER");
        this.clearanceLevel = clearanceLevel;
    }

    public int getClearanceLevel() {
        return this.clearanceLevel;
    }

    public void setClearanceLevel(int clearanceLevel) {
        this.clearanceLevel = clearanceLevel;
    }

    @Override
    public String toTxtRow() {
        return "COMMANDER" + SEP + this.staffId + SEP + this.name + SEP
                + this.facilityStation + SEP + this.clearanceLevel;
    }

    @Override
    public String toString() {
        return super.toString() + " | Clearance: L" + this.clearanceLevel;
    }

    @Override
    public void launchConsole(Scanner sc, ContinuityManager mgr, AIHelper ai) {
        int choice;
        do {
            ConsoleUI.printBanner("COMMANDER HQ - " + this.name + " (Level " + this.clearanceLevel + ")");
            System.out.println("  1. View Shift Outage Summary & Active Queue");
            System.out.println("  2. Escalate or Confirm Incident Containment");
            System.out.println("  3. Archive Contained Incident");
            System.out.println("  4. Generate Shift Handover Report");
            System.out.println("  5. Review AI Decision Audit Log");
            System.out.println("  6. Sign Out / Switch Staff");
            ConsoleUI.printDivider();

            choice = ConsoleUI.readSafeInt(sc, "Select option (1-6): ", 1, 6);

            switch (choice) {
                case 1:
                    mgr.bubbleSortByUrgencyDesc();
                    ConsoleUI.printAnalyticsMatrix(mgr.buildAnalyticsMatrix(), mgr.getQueueCount());
                    ConsoleUI.printIncidentTable(mgr.getQueue(), mgr.getQueueCount());
                    break;
                case 2:
                    handleEscalateOrContain(sc, mgr);
                    break;
                case 3:
                    handleArchiveDelete(sc, mgr);
                    break;
                case 4:
                    String report = mgr.exportHandoverReport(this.name + " (" + this.staffId + ")");
                    System.out.println(report);
                    System.out.println("  [SAVED] Shift handover written to data/recovery_handover.txt");
                    break;
                case 5:
                    ConsoleUI.printAiAuditLog("data/ai_log.txt");
                    break;
                case 6:
                    System.out.println("Signing out Commander " + this.name + "...");
                    break;
                default:
                    System.out.println("Invalid option.");
                    break;
            }
        } while (choice != 6);
    }

    private void handleEscalateOrContain(Scanner sc, ContinuityManager mgr) {
        ConsoleUI.printBanner("ESCALATE OR CONFIRM CONTAINMENT (Type 'back' anytime to cancel)");
        mgr.bubbleSortByUrgencyDesc();
        ConsoleUI.printIncidentTable(mgr.getQueue(), mgr.getQueueCount());
        if (mgr.getQueueCount() == 0) {
            return;
        }
        String targetId = ConsoleUI.readSafeStringOrBack(sc, "Enter Incident ID (or 'back'): ");
        if (targetId == null) {
            System.out.println("  Cancelled. Returning to menu.");
            return;
        }
        System.out.println("  1. Escalate to CRITICAL");
        System.out.println("  2. Confirm CONTAINED (requires min 8-char verification note)");
        System.out.println("  0. Back to Menu");
        int action = ConsoleUI.readSafeIntOrBack(sc, "Select action (0-2): ", 0, 2);
        if (action <= 0) {
            System.out.println("  Cancelled. Returning to menu.");
            return;
        }

        try {
            if (action == 1) {
                mgr.escalateIncident(targetId);
                mgr.saveIncidents();
                System.out.println("  [OK] " + targetId.toUpperCase() + " escalated to CRITICAL.");
            } else {
                String note = ConsoleUI.readSafeStringOrBack(sc,
                        "Verification note (min 8 chars, or 'back'): ");
                if (note == null) {
                    System.out.println("  Cancelled. Returning to menu.");
                    return;
                }
                mgr.markIncidentContained(targetId, note, this.staffId + " " + this.name);
                mgr.saveIncidents();
                System.out.println("  [OK] " + targetId.toUpperCase() + " marked CONTAINED and stamped.");
            }
        } catch (BusinessRuleException e) {
            System.out.println("  [BLOCKED] " + e.getMessage());
        }
    }

    private void handleArchiveDelete(Scanner sc, ContinuityManager mgr) {
        ConsoleUI.printBanner("ARCHIVE CONTAINED INCIDENT (Type 'back' to cancel)");
        mgr.bubbleSortByUrgencyDesc();
        ConsoleUI.printIncidentTable(mgr.getQueue(), mgr.getQueueCount());
        if (mgr.getQueueCount() == 0) {
            return;
        }
        String targetId = ConsoleUI.readSafeStringOrBack(sc, "Enter Incident ID to archive (or 'back'): ");
        if (targetId == null) {
            System.out.println("  Cancelled. Returning to menu.");
            return;
        }
        try {
            mgr.deleteIncidentById(targetId);
            mgr.saveIncidents();
            System.out.println("  [OK] " + targetId.toUpperCase() + " archived from active log.");
        } catch (BusinessRuleException e) {
            System.out.println("  [BLOCKED] " + e.getMessage());
        }
    }
}
