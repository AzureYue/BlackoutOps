package blackoutops;

import java.io.IOException;
import java.util.Scanner;

/**
 * Main entry point for BlackoutOps: Community Crisis & Outage Continuity System.
 * Loads .txt persistence, boots the zero-dependency local WebDashboardServer on
 * port 8080 safely inside try-catch, and runs the interactive Scanner CLI.
 */
public class MainApp {

    public static final int WEB_PORT = 8080;

    public static void main(String[] args) {
        ContinuityManager mgr = new ContinuityManager();
        mgr.loadAllData();
        AIHelper ai = new AIHelper();

        WebDashboardServer webServer = new WebDashboardServer(mgr, ai);
        try {
            webServer.start(WEB_PORT);
            System.out.println("[WEB] Local Offline-Safe Dashboard running at http://localhost:" + WEB_PORT);
        } catch (IOException e) {
            System.out.println("[WEB] Port " + WEB_PORT + " busy (" + e.getMessage()
                    + "). Continuing in Scanner CLI mode.");
        }

        Scanner sc = new Scanner(System.in);
        boolean running = true;

        while (running) {
            ConsoleUI.printBanner("BLACKOUTOPS: COMMUNITY CRISIS & OUTAGE CONTINUITY SYSTEM");
            System.out.println("  Track 7: Community & Social Impact (UN SDG 11 & SDG 9)");
            System.out.println("  Local Storage: data/incidents.txt (" + mgr.getQueueCount() + " records)");
            System.out.println("  AI Gateway   : " + (ai.isConfigured() ? "CONFIGURED (Online Ready)" : "OFFLINE FALLBACK MODE"));
            ConsoleUI.printDivider();
            System.out.println("  Authorized Staff Accounts:");
            Operator[] ops = mgr.getOperators();
            for (int i = 0; i < mgr.getOperatorCount(); i++) {
                System.out.println("    - " + ops[i].toString());
            }
            ConsoleUI.printDivider();
            System.out.println("  Enter Staff ID to login (e.g., OP01, OP02, CM01) or type EXIT to quit.");
            String inputId = ConsoleUI.readSafeString(sc, "Staff ID > ");

            if (inputId.equalsIgnoreCase("EXIT") || inputId.equalsIgnoreCase("QUIT")) {
                running = false;
            } else {
                Operator current = mgr.findOperatorById(inputId);
                if (current == null) {
                    System.out.println("[AUTH] Unknown Staff ID: " + inputId + ". Please try OP01, OP02, or CM01.");
                } else {
                    // Polymorphic dynamic binding: DutyResponder vs CrisisCommander
                    current.launchConsole(sc, mgr, ai);
                }
            }
        }

        mgr.saveIncidents();
        mgr.saveOperators();
        webServer.stop();
        sc.close();
        System.out.println("BlackoutOps shut down cleanly. All .txt records saved.");
    }
}
