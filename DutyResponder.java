package blackoutops;

import java.util.Scanner;

/**
 * Concrete subclass of Operator representing a frontline staff member
 * handling intake, logging, SOP lookup, and containment at a community facility.
 */
public class DutyResponder extends Operator {

    private String shiftCode;

    public DutyResponder() {
        super("OP00", "Frontline Responder", "Community Clinic", "RESPONDER");
        this.shiftCode = "SHIFT-A";
    }

    public DutyResponder(String staffId, String name, String facilityStation, String shiftCode) {
        super(staffId, name, facilityStation, "RESPONDER");
        this.shiftCode = shiftCode;
    }

    public String getShiftCode() {
        return this.shiftCode;
    }

    public void setShiftCode(String shiftCode) {
        this.shiftCode = shiftCode;
    }

    @Override
    public String toTxtRow() {
        return "RESPONDER" + SEP + this.staffId + SEP + this.name + SEP
                + this.facilityStation + SEP + this.shiftCode;
    }

    @Override
    public String toString() {
        return super.toString() + " | Shift: " + this.shiftCode;
    }

    @Override
    public void launchConsole(Scanner sc, ContinuityManager mgr, AIHelper ai) {
        int choice;
        do {
            ConsoleUI.printBanner("FRONTLINE DESK - " + this.name + " (" + this.facilityStation + ")");
            printNextActionHint(mgr);
            System.out.println("  1. View Active Crisis Queue");
            System.out.println("  2. Report New Outage or Cyber Disruption");
            System.out.println("  3. Open 3-Step Action Checklist (AI / Offline Playbook)");
            System.out.println("  4. Find an Incident (Keyword or Exact ID)");
            System.out.println("  5. Confirm Containment & Record Verification Note");
            System.out.println("  6. Sign Out / Switch Staff");
            ConsoleUI.printDivider();

            choice = ConsoleUI.readSafeInt(sc, "Select option (1-6): ", 1, 6);

            switch (choice) {
                case 1:
                    mgr.bubbleSortByUrgencyDesc();
                    ConsoleUI.printIncidentTable(mgr.getQueue(), mgr.getQueueCount());
                    break;
                case 2:
                    handleLogNewIncident(sc, mgr);
                    break;
                case 3:
                    handleRequestSOP(sc, mgr, ai);
                    break;
                case 4:
                    handleSearchIncidents(sc, mgr);
                    break;
                case 5:
                    handleMarkContained(sc, mgr);
                    break;
                case 6:
                    System.out.println("Signing out " + this.name + "...");
                    break;
                default:
                    System.out.println("Invalid option.");
                    break;
            }
        } while (choice != 6);
    }

    private void printNextActionHint(ContinuityManager mgr) {
        mgr.bubbleSortByUrgencyDesc();
        if (mgr.getQueueCount() > 0 && !mgr.getQueue()[0].getStatus().equals("CONTAINED")) {
            CrisisIncident top = mgr.getQueue()[0];
            System.out.println("  NEXT PRIORITY: " + top.getIncId() + " (" + top.getStatus()
                    + ", Score " + top.computeUrgencyScore() + ") - " + top.getFacilityName());
            ConsoleUI.printDivider();
        }
    }

    private void handleLogNewIncident(Scanner sc, ContinuityManager mgr) {
        ConsoleUI.printBanner("REPORT NEW OUTAGE OR CYBER DISRUPTION (Type 'back' anytime to cancel)");
        System.out.println("  1. Cyber / Portal Disruption (Ransomware, Cloud Outage, Locked System)");
        System.out.println("  2. Power / Utility Blackout (Power Trip, UPS Low, Fiber/ISP Cut)");
        System.out.println("  0. Back to Menu");
        int typeChoice = ConsoleUI.readSafeIntOrBack(sc, "Select category (0-2): ", 0, 2);
        if (typeChoice <= 0) {
            System.out.println("  Cancelled. Returning to menu.");
            return;
        }

        String incId = mgr.generateNextIncidentId();
        String facility = ConsoleUI.readSafeStringOrBack(sc, "Facility Name (or 'back'): ");
        if (facility == null) {
            System.out.println("  Cancelled. Returning to menu.");
            return;
        }

        String defaultNow = ConsoleUI.currentTimestamp();
        String timestamp = ConsoleUI.readOptionalStringOrBack(sc,
                "Timestamp [Press Enter for " + defaultNow + ", or 'back']: ", defaultNow);
        if (timestamp == null) {
            System.out.println("  Cancelled. Returning to menu.");
            return;
        }

        String rawDesc = ConsoleUI.readSafeStringOrBack(sc,
                "What happened? (IC/phone/passwords auto-masked, or 'back'): ");
        if (rawDesc == null) {
            System.out.println("  Cancelled. Returning to menu.");
            return;
        }

        int severity = ConsoleUI.readSafeIntOrBack(sc, "Severity (1=Minor to 5=Critical, or 'back'): ", 1, 5);
        if (severity == -1) {
            System.out.println("  Cancelled. Returning to menu.");
            return;
        }

        CrisisIncident inc;
        if (typeChoice == 1) {
            String affectedSystem = ConsoleUI.readSafeStringOrBack(sc,
                    "Affected System (e.g., Clinic HIS Portal, or 'back'): ");
            if (affectedSystem == null) {
                System.out.println("  Cancelled. Returning to menu.");
                return;
            }
            String breachAns = ConsoleUI.readSafeStringOrBack(sc,
                    "Suspected Data Breach or Ransomware? (Y/N, or 'back'): ");
            if (breachAns == null) {
                System.out.println("  Cancelled. Returning to menu.");
                return;
            }
            boolean suspectedBreach = breachAns.equalsIgnoreCase("Y") || breachAns.equalsIgnoreCase("YES");
            inc = new CyberDisruption(incId, facility, timestamp, rawDesc, "OPEN", severity, "",
                    affectedSystem, suspectedBreach);
        } else {
            int backupMins = ConsoleUI.readSafeIntOrBack(sc,
                    "Backup Power Remaining (minutes, 0-1440, or 'back'): ", 0, 1440);
            if (backupMins == -1) {
                System.out.println("  Cancelled. Returning to menu.");
                return;
            }
            int peopleAffected = ConsoleUI.readSafeIntOrBack(sc,
                    "Estimated People Affected (0-100000, or 'back'): ", 0, 100000);
            if (peopleAffected == -1) {
                System.out.println("  Cancelled. Returning to menu.");
                return;
            }
            inc = new UtilityBlackout(incId, facility, timestamp, rawDesc, "OPEN", severity, "",
                    backupMins, peopleAffected);
        }

        try {
            String alert = mgr.addIncident(inc);
            mgr.saveIncidents();
            System.out.println("\n  [SAVED] Incident " + inc.getIncId() + " recorded.");
            if (alert != null && !alert.isEmpty()) {
                System.out.println("  " + alert);
            }
        } catch (BusinessRuleException e) {
            System.out.println("\n  [BLOCKED] " + e.getMessage());
        }
    }

    private void handleRequestSOP(Scanner sc, ContinuityManager mgr, AIHelper ai) {
        ConsoleUI.printBanner("3-STEP ACTION CHECKLIST (Type 'back' to return)");
        mgr.bubbleSortByUrgencyDesc();
        ConsoleUI.printIncidentTable(mgr.getQueue(), mgr.getQueueCount());
        if (mgr.getQueueCount() == 0) {
            return;
        }
        String targetId = ConsoleUI.readSafeStringOrBack(sc, "Enter Incident ID (e.g., INC001, or 'back'): ");
        if (targetId == null) {
            return;
        }
        CrisisIncident inc = mgr.searchIncident(targetId);
        if (inc == null) {
            System.out.println("  No incident found with ID: " + targetId);
            return;
        }

        System.out.println("\n  Preparing checklist for " + inc.getIncId()
                + " (" + inc.getFacilityName() + ")...");
        String prompt = ai.buildCrisisPrompt(inc);
        try {
            String aiPlan = ai.ask(prompt);
            System.out.println("\n-------------- AI-ASSISTED ACTION PLAN (LOGGED) --------------");
            System.out.println(aiPlan);
            System.out.println("--------------------------------------------------------------");
        } catch (AIServiceException e) {
            System.out.println("\n  [LOCAL PLAYBOOK ACTIVE] " + e.getMessage());
            System.out.println("------------ VERIFIED LOCAL PLAYBOOK (OFFLINE) ---------------");
            System.out.println(inc.getFallbackSOP());
            System.out.println("--------------------------------------------------------------");
        }
    }

    private void handleSearchIncidents(Scanner sc, ContinuityManager mgr) {
        ConsoleUI.printBanner("FIND AN INCIDENT (Type 'back' anytime to return)");
        System.out.println("  1. Search by Keyword (Facility, Description, or Status)");
        System.out.println("  2. Lookup by Exact Incident ID");
        System.out.println("  0. Back to Menu");
        int mode = ConsoleUI.readSafeIntOrBack(sc, "Select search mode (0-2): ", 0, 2);
        if (mode <= 0) {
            return;
        }

        if (mode == 1) {
            String keyword = ConsoleUI.readSafeStringOrBack(sc, "Enter keyword (or 'back'): ");
            if (keyword == null) {
                return;
            }
            String activeAns = ConsoleUI.readSafeStringOrBack(sc, "Show active incidents only? (Y/N, or 'back'): ");
            if (activeAns == null) {
                return;
            }
            boolean activeOnly = activeAns.equalsIgnoreCase("Y") || activeAns.equalsIgnoreCase("YES");
            CrisisIncident[] matches = mgr.searchIncident(keyword, activeOnly);
            if (matches.length == 0) {
                System.out.println("  No incidents matched: " + keyword);
            } else {
                ConsoleUI.printIncidentTable(matches, matches.length);
            }
        } else {
            String targetId = ConsoleUI.readSafeStringOrBack(sc, "Enter exact Incident ID (e.g., INC002, or 'back'): ");
            if (targetId == null) {
                return;
            }
            mgr.bubbleSortByIdAsc();
            int idx = mgr.binarySearchById(targetId);
            CrisisIncident found = (idx != -1) ? mgr.getQueue()[idx] : null;
            mgr.bubbleSortByUrgencyDesc();
            if (found == null) {
                System.out.println("  No incident found with ID: " + targetId);
            } else {
                CrisisIncident[] single = new CrisisIncident[1];
                single[0] = found;
                ConsoleUI.printIncidentTable(single, 1);
            }
        }
    }

    private void handleMarkContained(Scanner sc, ContinuityManager mgr) {
        ConsoleUI.printBanner("CONFIRM CONTAINMENT (Type 'back' anytime to cancel)");
        mgr.bubbleSortByUrgencyDesc();
        ConsoleUI.printIncidentTable(mgr.getQueue(), mgr.getQueueCount());
        if (mgr.getQueueCount() == 0) {
            return;
        }
        String targetId = ConsoleUI.readSafeStringOrBack(sc, "Enter Incident ID to mark CONTAINED (or 'back'): ");
        if (targetId == null) {
            System.out.println("  Cancelled. Returning to menu.");
            return;
        }
        String note = ConsoleUI.readSafeStringOrBack(sc,
                "Verification note (min 8 chars, how the site was stabilized, or 'back'): ");
        if (note == null) {
            System.out.println("  Cancelled. Returning to menu.");
            return;
        }
        try {
            mgr.markIncidentContained(targetId, note, this.staffId + " " + this.name);
            mgr.saveIncidents();
            System.out.println("  [OK] " + targetId.toUpperCase() + " marked CONTAINED and stamped.");
        } catch (BusinessRuleException e) {
            System.out.println("  [BLOCKED] " + e.getMessage());
        }
    }
}
