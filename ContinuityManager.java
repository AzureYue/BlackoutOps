package blackoutops;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.util.Random;
import java.util.Scanner;

/**
 * Core plain-array engine managing CrisisIncident[] and Operator[] arrays,
 * enforcing the 4 deterministic business rules, Chapter 5 sorting/searching
 * algorithms, 2D analytics matrix, and Chapter 7 .txt persistence.
 */
public class ContinuityManager {

    public static final int MAX_INCIDENTS = 200;
    public static final int MAX_OPERATORS = 50;
    public static final String DATA_DIR = "data";
    public static final String OPERATORS_FILE = "data/operators.txt";
    public static final String INCIDENTS_FILE = "data/incidents.txt";
    public static final String HANDOVER_FILE = "data/recovery_handover.txt";

    private CrisisIncident[] queue = new CrisisIncident[MAX_INCIDENTS];
    private int queueCount = 0;

    private Operator[] operators = new Operator[MAX_OPERATORS];
    private int operatorCount = 0;

    public ContinuityManager() {
        ensureDataDir();
    }

    private void ensureDataDir() {
        File dir = new File(DATA_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }
    }

    public CrisisIncident[] getQueue() {
        return this.queue;
    }

    public int getQueueCount() {
        return this.queueCount;
    }

    public Operator[] getOperators() {
        return this.operators;
    }

    public int getOperatorCount() {
        return this.operatorCount;
    }

    /**
     * Generates the next sequential Incident ID (e.g., INC006).
     */
    public String generateNextIncidentId() {
        int maxNum = 0;
        for (int i = 0; i < queueCount; i++) {
            String id = queue[i].getIncId();
            if (id != null && id.length() >= 4 && id.toUpperCase().startsWith("INC")) {
                try {
                    int num = Integer.parseInt(id.substring(3));
                    if (num > maxNum) {
                        maxNum = num;
                    }
                } catch (NumberFormatException e) {
                    // Ignore non-numeric suffix
                }
            }
        }
        int next = maxNum + 1;
        if (next < 10) {
            return "INC00" + next;
        } else if (next < 100) {
            return "INC0" + next;
        }
        return "INC" + next;
    }

    /**
     * Rule 4 — Zero-Regex PII Scrubbing.
     */
    public static String scrubSensitivePII(String raw) {
        if (raw == null) {
            return "";
        }
        String noPipes = raw.replace('|', '/').replace('\n', ' ').replace('\r', ' ');
        String[] words = noPipes.split(" ");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < words.length; i++) {
            String w = words[i];
            String lower = w.toLowerCase();
            boolean isSecret = lower.startsWith("password=") || lower.startsWith("pwd:") || lower.startsWith("tac:");
            int digitCount = 0;
            for (int j = 0; j < w.length(); j++) {
                if (Character.isDigit(w.charAt(j))) {
                    digitCount++;
                }
            }
            if (isSecret) {
                sb.append("[REDACTED-SECRET]");
            } else if (digitCount >= 6) {
                sb.append("[REDACTED-NUM]");
            } else {
                sb.append(w);
            }
            if (i < words.length - 1) {
                sb.append(" ");
            }
        }
        return sb.toString().trim();
    }

    /**
     * Adds a new CrisisIncident enforcing Rules #1, #2, and #4.
     */
    public synchronized String addIncident(CrisisIncident inc) throws BusinessRuleException {
        if (inc == null) {
            throw new BusinessRuleException("Cannot add null incident.");
        }
        if (queueCount >= MAX_INCIDENTS) {
            throw new BusinessRuleException("Incident queue is full (max " + MAX_INCIDENTS + ").");
        }

        // Rule 4: Scrub PII & pipes
        inc.setFacilityName(scrubSensitivePII(inc.getFacilityName()));
        inc.setDescription(scrubSensitivePII(inc.getDescription()));
        inc.setContainmentNote(scrubSensitivePII(inc.getContainmentNote()));
        if (inc instanceof CyberDisruption) {
            CyberDisruption c = (CyberDisruption) inc;
            c.setAffectedSystem(scrubSensitivePII(c.getAffectedSystem()));
        }

        // Rule 2: Duplicate Active Facility Lock (Linear Search)
        for (int i = 0; i < queueCount; i++) {
            CrisisIncident existing = queue[i];
            if (existing.getFacilityName().equalsIgnoreCase(inc.getFacilityName())
                    && existing.getCategoryCode().equalsIgnoreCase(inc.getCategoryCode())
                    && !existing.getStatus().equals("CONTAINED")) {
                throw new BusinessRuleException("Duplicate active " + inc.getCategoryCode()
                        + " incident already open for " + inc.getFacilityName()
                        + ". Escalate existing ticket " + existing.getIncId() + " instead.");
            }
        }

        // Rule 1: Critical Threshold Auto-Escalation
        String supervisorAlert = "";
        boolean autoEscalate = false;
        if (inc instanceof UtilityBlackout && ((UtilityBlackout) inc).getBackupPowerMinutes() < 30) {
            autoEscalate = true;
            supervisorAlert = "[SUPERVISOR ALERT - RULE #1] Backup power below 30 mins! "
                    + inc.getIncId() + " auto-escalated to CRITICAL.";
        } else if (inc instanceof CyberDisruption && ((CyberDisruption) inc).isSuspectedBreach()) {
            autoEscalate = true;
            supervisorAlert = "[SUPERVISOR ALERT - RULE #1] Suspected breach detected! "
                    + inc.getIncId() + " auto-escalated to CRITICAL.";
        }
        if (autoEscalate && !inc.getStatus().equals("CONTAINED")) {
            inc.setStatus("CRITICAL");
        }

        queue[queueCount++] = inc;
        return supervisorAlert;
    }

    /**
     * Marks an incident as CONTAINED (overloaded convenience method).
     */
    public synchronized void markIncidentContained(String incId, String note) throws BusinessRuleException {
        markIncidentContained(incId, note, "");
    }

    /**
     * Marks an incident as CONTAINED, blocking already-CONTAINED tickets,
     * enforcing a minimum 8-character scrubbed verification note, and
     * automatically prepending a staff accountability timestamp stamp.
     */
    public synchronized void markIncidentContained(String incId, String note, String verifiedBy)
            throws BusinessRuleException {
        CrisisIncident target = searchIncident(incId);
        if (target == null) {
            throw new BusinessRuleException("Incident not found: " + incId);
        }
        if ("CONTAINED".equals(target.getStatus())) {
            throw new BusinessRuleException("Incident " + target.getIncId()
                    + " is already CONTAINED. To log a new outage at "
                    + target.getFacilityName() + ", report a new incident instead.");
        }
        String cleanNote = scrubSensitivePII(note);
        if (cleanNote.length() < 8) {
            throw new BusinessRuleException(
                    "Verification note must be at least 8 characters describing how the site was stabilized.");
        }
        String finalNote = cleanNote;
        if (verifiedBy != null && !verifiedBy.trim().isEmpty()) {
            String safeVerifier = scrubSensitivePII(verifiedBy);
            finalNote = "[" + safeVerifier + " @ " + ConsoleUI.currentTimestamp() + "] " + cleanNote;
        }
        target.setContainmentNote(finalNote);
        target.setStatus("CONTAINED");
    }

    /**
     * Escalates an active incident to CRITICAL status.
     */
    public synchronized void escalateIncident(String incId) throws BusinessRuleException {
        CrisisIncident target = searchIncident(incId);
        if (target == null) {
            throw new BusinessRuleException("Incident not found: " + incId);
        }
        if (target.getStatus().equals("CONTAINED")) {
            throw new BusinessRuleException("Cannot escalate an already CONTAINED incident (" + incId + ").");
        }
        target.setStatus("CRITICAL");
    }

    /**
     * Rule 3 — Mandatory Containment Verification Gate + manual array left-shift deletion.
     */
    public synchronized void deleteIncidentById(String incId) throws BusinessRuleException {
        int idx = -1;
        for (int i = 0; i < queueCount; i++) {
            if (queue[i].getIncId().equalsIgnoreCase(incId)) {
                idx = i;
                break;
            }
        }
        if (idx == -1) {
            throw new BusinessRuleException("Incident not found: " + incId);
        }
        CrisisIncident target = queue[idx];
        if (!target.getStatus().equals("CONTAINED") || target.getContainmentNote().trim().isEmpty()) {
            throw new BusinessRuleException("Deletion blocked: Incident " + target.getIncId()
                    + " must be marked CONTAINED with a verification note before archiving.");
        }
        for (int i = idx; i < queueCount - 1; i++) {
            queue[i] = queue[i + 1];
        }
        queue[--queueCount] = null;
    }

    /**
     * Chapter 5: Bubble Sort descending by computeUrgencyScore().
     */
    public synchronized void bubbleSortByUrgencyDesc() {
        for (int pass = 0; pass < queueCount - 1; pass++) {
            for (int i = 0; i < queueCount - 1 - pass; i++) {
                if (queue[i].computeUrgencyScore() < queue[i + 1].computeUrgencyScore()) {
                    CrisisIncident temp = queue[i];
                    queue[i] = queue[i + 1];
                    queue[i + 1] = temp;
                }
            }
        }
    }

    /**
     * Chapter 5: Bubble Sort ascending by incId via compareTo() (required before Binary Search).
     */
    public synchronized void bubbleSortByIdAsc() {
        for (int pass = 0; pass < queueCount - 1; pass++) {
            for (int i = 0; i < queueCount - 1 - pass; i++) {
                if (queue[i].compareTo(queue[i + 1]) > 0) {
                    CrisisIncident temp = queue[i];
                    queue[i] = queue[i + 1];
                    queue[i + 1] = temp;
                }
            }
        }
    }

    /**
     * Chapter 5: Binary Search by exact incId (requires queue sorted ascending by incId).
     */
    public synchronized int binarySearchById(String targetId) {
        if (targetId == null) {
            return -1;
        }
        int low = 0;
        int high = queueCount - 1;
        while (low <= high) {
            int middle = (low + high) / 2;
            int cmp = queue[middle].getIncId().compareToIgnoreCase(targetId.trim());
            if (cmp == 0) {
                return middle;
            } else if (cmp < 0) {
                low = middle + 1;
            } else {
                high = middle - 1;
            }
        }
        return -1;
    }

    /**
     * Chapter 8 Overloaded Search #1: Linear search by exact Incident ID.
     */
    public synchronized CrisisIncident searchIncident(String id) {
        if (id == null) {
            return null;
        }
        for (int i = 0; i < queueCount; i++) {
            if (queue[i].getIncId().equalsIgnoreCase(id.trim())) {
                return queue[i];
            }
        }
        return null;
    }

    /**
     * Chapter 8 Overloaded Search #2: Linear search by keyword with optional activeOnly filter.
     */
    public synchronized CrisisIncident[] searchIncident(String keyword, boolean activeOnly) {
        return linearSearchByKeyword(keyword, activeOnly);
    }

    /**
     * Chapter 5: Linear Search scanning facilityName, description, and status case-insensitively.
     */
    public synchronized CrisisIncident[] linearSearchByKeyword(String keyword) {
        return linearSearchByKeyword(keyword, false);
    }

    private CrisisIncident[] linearSearchByKeyword(String keyword, boolean activeOnly) {
        String kw = (keyword == null) ? "" : keyword.trim().toLowerCase();
        CrisisIncident[] temp = new CrisisIncident[queueCount];
        int matchCount = 0;
        for (int i = 0; i < queueCount; i++) {
            CrisisIncident inc = queue[i];
            if (activeOnly && inc.getStatus().equals("CONTAINED")) {
                continue;
            }
            boolean match = inc.getFacilityName().toLowerCase().contains(kw)
                    || inc.getDescription().toLowerCase().contains(kw)
                    || inc.getStatus().toLowerCase().contains(kw)
                    || inc.getIncId().toLowerCase().contains(kw);
            if (match) {
                temp[matchCount++] = inc;
            }
        }
        CrisisIncident[] result = new CrisisIncident[matchCount];
        for (int i = 0; i < matchCount; i++) {
            result[i] = temp[i];
        }
        return result;
    }

    /**
     * Chapter 5: 2D int[2][3] Analytics Matrix.
     */
    public synchronized int[][] buildAnalyticsMatrix() {
        int[][] matrix = new int[2][3];
        for (int i = 0; i < queueCount; i++) {
            CrisisIncident inc = queue[i];
            int row = inc.getCategoryCode().equals("CYBER") ? 0 : 1;
            int col = 0;
            if (inc.getStatus().equals("CRITICAL")) {
                col = 1;
            } else if (inc.getStatus().equals("CONTAINED")) {
                col = 2;
            }
            matrix[row][col]++;
        }
        return matrix;
    }

    public Operator findOperatorById(String staffId) {
        if (staffId == null) {
            return null;
        }
        for (int i = 0; i < operatorCount; i++) {
            if (operators[i].getStaffId().equalsIgnoreCase(staffId.trim())) {
                return operators[i];
            }
        }
        return null;
    }

    public synchronized void loadAllData() {
        ensureDataDir();
        loadOperators();
        loadIncidents();
    }

    private void loadOperators() {
        operatorCount = 0;
        File file = new File(OPERATORS_FILE);
        if (!file.exists()) {
            seedDefaultOperators();
            saveOperators();
            return;
        }
        Scanner fileScanner = null;
        try {
            fileScanner = new Scanner(new FileInputStream(file));
            while (fileScanner.hasNextLine() && operatorCount < MAX_OPERATORS) {
                String line = fileScanner.nextLine().trim();
                if (line.isEmpty()) {
                    continue;
                }
                String[] parts = line.split("\\|", -1);
                if (parts.length < 5) {
                    continue;
                }
                String role = parts[0].trim().toUpperCase();
                String id = parts[1].trim();
                String name = parts[2].trim();
                String station = parts[3].trim();
                String extra = parts[4].trim();
                if (role.equals("COMMANDER")) {
                    int lvl = 2;
                    try {
                        lvl = Integer.parseInt(extra);
                    } catch (NumberFormatException e) {
                        lvl = 2;
                    }
                    operators[operatorCount++] = new CrisisCommander(id, name, station, lvl);
                } else {
                    operators[operatorCount++] = new DutyResponder(id, name, station, extra);
                }
            }
        } catch (FileNotFoundException e) {
            seedDefaultOperators();
        } finally {
            if (fileScanner != null) {
                fileScanner.close();
            }
        }
    }

    private void seedDefaultOperators() {
        operators[operatorCount++] = new DutyResponder("OP01", "Aina Sofea", "Klinik Kesihatan Pantai", "SHIFT-A");
        operators[operatorCount++] = new DutyResponder("OP02", "Hafiz Rahman", "PPS Dewan Komuniti Shah Alam", "SHIFT-B");
        operators[operatorCount++] = new CrisisCommander("CM01", "Dr. Kavitha Nair", "UM & Lembah Pantai Crisis HQ", 3);
    }

    private void loadIncidents() {
        queueCount = 0;
        File file = new File(INCIDENTS_FILE);
        if (!file.exists()) {
            return;
        }
        Scanner fileScanner = null;
        try {
            fileScanner = new Scanner(new FileInputStream(file));
            while (fileScanner.hasNextLine() && queueCount < MAX_INCIDENTS) {
                String line = fileScanner.nextLine().trim();
                if (line.isEmpty()) {
                    continue;
                }
                String[] parts = line.split("\\|", -1);
                if (parts.length < 10) {
                    continue;
                }
                String type = parts[0].trim().toUpperCase();
                String incId = parts[1].trim();
                String facility = parts[2].trim();
                String timestamp = parts[3].trim();
                String desc = parts[4].trim();
                String status = parts[5].trim();
                int severity = 3;
                try {
                    severity = Integer.parseInt(parts[6].trim());
                } catch (NumberFormatException e) {
                    severity = 3;
                }
                String note = parts[7].trim();

                if (type.equals("CYBER")) {
                    String sys = parts[8].trim();
                    boolean breach = Boolean.parseBoolean(parts[9].trim());
                    queue[queueCount++] = new CyberDisruption(incId, facility, timestamp, desc,
                            status, severity, note, sys, breach);
                } else if (type.equals("UTILITY")) {
                    int mins = 60;
                    int people = 10;
                    try {
                        mins = Integer.parseInt(parts[8].trim());
                        people = Integer.parseInt(parts[9].trim());
                    } catch (NumberFormatException e) {
                        mins = 60;
                        people = 10;
                    }
                    queue[queueCount++] = new UtilityBlackout(incId, facility, timestamp, desc,
                            status, severity, note, mins, people);
                }
            }
        } catch (FileNotFoundException e) {
            // Handled cleanly
        } finally {
            if (fileScanner != null) {
                fileScanner.close();
            }
        }
    }

    public synchronized void saveOperators() {
        ensureDataDir();
        PrintWriter out = null;
        try {
            out = new PrintWriter(new FileOutputStream(OPERATORS_FILE));
            for (int i = 0; i < operatorCount; i++) {
                out.println(operators[i].toTxtRow());
            }
        } catch (FileNotFoundException e) {
            System.out.println("[WARN] Unable to save operators.txt: " + e.getMessage());
        } finally {
            if (out != null) {
                out.close();
            }
        }
    }

    public synchronized void saveIncidents() {
        ensureDataDir();
        PrintWriter out = null;
        try {
            out = new PrintWriter(new FileOutputStream(INCIDENTS_FILE));
            for (int i = 0; i < queueCount; i++) {
                out.println(queue[i].toTxtRow());
            }
        } catch (FileNotFoundException e) {
            System.out.println("[WARN] Unable to save incidents.txt: " + e.getMessage());
        } finally {
            if (out != null) {
                out.close();
            }
        }
    }

    public synchronized String exportHandoverReport(String commanderName) {
        ensureDataDir();
        bubbleSortByUrgencyDesc();
        int[][] m = buildAnalyticsMatrix();
        int totalContained = m[0][2] + m[1][2];
        double containmentPct = (queueCount == 0) ? 0.0 : ((double) totalContained / (double) queueCount) * 100.0;

        Random rng = new Random();
        int refCode = 100000 + rng.nextInt(900000);
        String refId = "BOPS-HND-" + refCode;

        StringBuilder sb = new StringBuilder();
        sb.append("================================================================================\n");
        sb.append("             BLACKOUTOPS POST-OUTAGE CONTINUITY HANDOVER REPORT                 \n");
        sb.append("================================================================================\n");
        sb.append("Handover Reference ID : ").append(refId).append("\n");
        sb.append("Authorized Commander  : ").append(commanderName).append("\n");
        sb.append("Total Incidents       : ").append(queueCount).append("\n");
        sb.append(String.format("Containment Rate      : %.1f%% (%d/%d contained)\n",
                containmentPct, totalContained, queueCount));
        sb.append("--------------------------------------------------------------------------------\n");
        sb.append("2D ANALYTICS MATRIX (Category x Status)\n");
        sb.append(String.format("%-12s | %-8s | %-10s | %-10s | %-8s\n",
                "CATEGORY", "OPEN", "CRITICAL", "CONTAINED", "TOTAL"));
        sb.append("--------------------------------------------------------------------------------\n");
        sb.append(String.format("%-12s | %-8d | %-10d | %-10d | %-8d\n",
                "CYBER", m[0][0], m[0][1], m[0][2], m[0][0] + m[0][1] + m[0][2]));
        sb.append(String.format("%-12s | %-8d | %-10d | %-10d | %-8d\n",
                "UTILITY", m[1][0], m[1][1], m[1][2], m[1][0] + m[1][1] + m[1][2]));
        sb.append("--------------------------------------------------------------------------------\n");
        sb.append("PRIORITIZED INCIDENT LOG (Sorted by Urgency Score Descending)\n");
        sb.append(String.format("%-7s | %-7s | %-9s | %-5s | %-28s | %s\n",
                "ID", "TYPE", "STATUS", "SCORE", "FACILITY", "CONTAINMENT NOTE"));
        sb.append("--------------------------------------------------------------------------------\n");
        for (int i = 0; i < queueCount; i++) {
            CrisisIncident inc = queue[i];
            String fac = inc.getFacilityName();
            if (fac.length() > 28) {
                fac = fac.substring(0, 25) + "...";
            }
            String note = inc.getContainmentNote().isEmpty() ? "-" : inc.getContainmentNote();
            sb.append(String.format("%-7s | %-7s | %-9s | %-5d | %-28s | %s\n",
                    inc.getIncId(), inc.getCategoryCode(), inc.getStatus(),
                    inc.computeUrgencyScore(), fac, note));
        }
        sb.append("================================================================================\n");

        PrintWriter out = null;
        try {
            out = new PrintWriter(new FileOutputStream(HANDOVER_FILE));
            out.print(sb.toString());
        } catch (FileNotFoundException e) {
            sb.append("\n[WARN] Failed to write file: ").append(e.getMessage()).append("\n");
        } finally {
            if (out != null) {
                out.close();
            }
        }
        return sb.toString();
    }
}
