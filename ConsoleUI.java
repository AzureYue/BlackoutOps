package blackoutops;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Scanner;

/**
 * Static utility class providing bulletproof Scanner input guards,
 * universal "back" cancel helpers, printf-aligned operational tables,
 * urgency bars, and shift summary rendering.
 */
public class ConsoleUI {

    public static void printBanner(String title) {
        System.out.println();
        System.out.println("================================================================================");
        System.out.printf("  %s%n", title);
        System.out.println("================================================================================");
    }

    public static void printDivider() {
        System.out.println("--------------------------------------------------------------------------------");
    }

    /**
     * Returns the current local timestamp formatted as yyyy-MM-dd HH:mm.
     */
    public static String currentTimestamp() {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm");
        return sdf.format(new Date());
    }

    /**
     * Safely reads an integer within [min, max] without ever crashing on NumberFormatException.
     */
    public static int readSafeInt(Scanner sc, String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            if (!sc.hasNextLine()) {
                return min;
            }
            String line = sc.nextLine().trim();
            try {
                int val = Integer.parseInt(line);
                if (val >= min && val <= max) {
                    return val;
                }
                System.out.println("  Please enter a number between " + min + " and " + max + ".");
            } catch (NumberFormatException e) {
                System.out.println("  Invalid number. Please enter digits only.");
            }
        }
    }

    /**
     * Safely reads an integer within [min, max], or returns -1 if the user types "back".
     */
    public static int readSafeIntOrBack(Scanner sc, String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            if (!sc.hasNextLine()) {
                return -1;
            }
            String line = sc.nextLine().trim();
            if (line.equalsIgnoreCase("back")) {
                return -1;
            }
            try {
                int val = Integer.parseInt(line);
                if (val >= min && val <= max) {
                    return val;
                }
                System.out.println("  Please enter a number between " + min + " and " + max + " (or type 'back' to cancel).");
            } catch (NumberFormatException e) {
                System.out.println("  Invalid number. Please enter digits only (or type 'back' to cancel).");
            }
        }
    }

    /**
     * Safely reads a non-empty String line from Scanner.
     */
    public static String readSafeString(Scanner sc, String prompt) {
        while (true) {
            System.out.print(prompt);
            if (!sc.hasNextLine()) {
                return "";
            }
            String line = sc.nextLine().trim();
            if (!line.isEmpty()) {
                return line;
            }
            System.out.println("  This field cannot be blank. Please try again.");
        }
    }

    /**
     * Safely reads a non-empty String line, or returns null if the user types "back".
     */
    public static String readSafeStringOrBack(Scanner sc, String prompt) {
        while (true) {
            System.out.print(prompt);
            if (!sc.hasNextLine()) {
                return null;
            }
            String line = sc.nextLine().trim();
            if (line.equalsIgnoreCase("back")) {
                return null;
            }
            if (!line.isEmpty()) {
                return line;
            }
            System.out.println("  This field cannot be blank (or type 'back' to cancel).");
        }
    }

    /**
     * Reads an optional String line; returns defaultValue if the operator presses Enter.
     */
    public static String readOptionalString(Scanner sc, String prompt, String defaultValue) {
        System.out.print(prompt);
        if (!sc.hasNextLine()) {
            return defaultValue;
        }
        String line = sc.nextLine().trim();
        return line.isEmpty() ? defaultValue : line;
    }

    /**
     * Reads an optional String line; returns defaultValue if Enter is pressed,
     * or returns null if the user types "back".
     */
    public static String readOptionalStringOrBack(Scanner sc, String prompt, String defaultValue) {
        System.out.print(prompt);
        if (!sc.hasNextLine()) {
            return null;
        }
        String line = sc.nextLine().trim();
        if (line.equalsIgnoreCase("back")) {
            return null;
        }
        return line.isEmpty() ? defaultValue : line;
    }

    /**
     * Builds an ASCII urgency bar (10 slots) for a score 0..100.
     */
    public static String buildUrgencyBar(int score) {
        int filled = score / 10;
        if (filled > 10) {
            filled = 10;
        }
        if (filled < 0) {
            filled = 0;
        }
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < 10; i++) {
            sb.append(i < filled ? '#' : '-');
        }
        sb.append("]");
        return sb.toString();
    }

    /**
     * Prints a printf-aligned table of CrisisIncident objects, displaying the
     * verification note directly underneath CONTAINED rows.
     */
    public static void printIncidentTable(CrisisIncident[] arr, int count) {
        if (count == 0) {
            System.out.println("  No incidents currently recorded.");
            return;
        }
        System.out.println();
        System.out.printf("%-7s | %-7s | %-9s | %-16s | %-26s | %s%n",
                "ID", "TYPE", "STATUS", "URGENCY", "FACILITY", "SUMMARY");
        printDivider();
        for (int i = 0; i < count; i++) {
            CrisisIncident inc = arr[i];
            int score = inc.computeUrgencyScore();
            String urgencyStr = String.format("%3d %s", score, buildUrgencyBar(score));
            String fac = inc.getFacilityName();
            if (fac.length() > 26) {
                fac = fac.substring(0, 23) + "...";
            }
            String desc = inc.getDescription();
            System.out.printf("%-7s | %-7s | %-9s | %-16s | %-26s | %s%n",
                    inc.getIncId(), inc.getCategoryCode(), inc.getStatus(), urgencyStr, fac, desc);
            if ("CONTAINED".equals(inc.getStatus()) && !inc.getContainmentNote().trim().isEmpty()) {
                System.out.println("        -> Verified: " + inc.getContainmentNote());
            }
        }
        printDivider();
    }

    /**
     * Prints the Shift Outage Summary backed by the 2D int[2][3] analytics matrix.
     */
    public static void printAnalyticsMatrix(int[][] matrix, int totalCount) {
        int totalContained = matrix[0][2] + matrix[1][2];
        double pct = (totalCount == 0) ? 0.0 : ((double) totalContained / (double) totalCount) * 100.0;
        printBanner("SHIFT OUTAGE SUMMARY (BY CATEGORY & STATUS)");
        System.out.printf("%-12s | %-8s | %-10s | %-10s | %-8s%n",
                "CATEGORY", "OPEN", "CRITICAL", "CONTAINED", "TOTAL");
        printDivider();
        System.out.printf("%-12s | %-8d | %-10d | %-10d | %-8d%n",
                "CYBER", matrix[0][0], matrix[0][1], matrix[0][2],
                matrix[0][0] + matrix[0][1] + matrix[0][2]);
        System.out.printf("%-12s | %-8d | %-10d | %-10d | %-8d%n",
                "UTILITY", matrix[1][0], matrix[1][1], matrix[1][2],
                matrix[1][0] + matrix[1][1] + matrix[1][2]);
        printDivider();
        System.out.printf("Total Incidents: %d | Contained: %d (%.1f%%)%n", totalCount, totalContained, pct);
    }

    /**
     * Displays the contents of data/ai_log.txt using Scanner + FileInputStream.
     */
    public static void printAiAuditLog(String logPath) {
        printBanner("AI DECISION AUDIT LOG (" + logPath + ")");
        File f = new File(logPath);
        if (!f.exists()) {
            System.out.println("  No online AI plans logged yet. Run an online checklist to create entries.");
            return;
        }
        Scanner fileSc = null;
        try {
            fileSc = new Scanner(new FileInputStream(f));
            int lines = 0;
            while (fileSc.hasNextLine()) {
                System.out.println(fileSc.nextLine());
                lines++;
            }
            if (lines == 0) {
                System.out.println("  Audit log is currently empty.");
            }
        } catch (FileNotFoundException e) {
            System.out.println("  Unable to open AI audit log.");
        } finally {
            if (fileSc != null) {
                fileSc.close();
            }
        }
    }
}
