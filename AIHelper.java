package blackoutops;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Single AI Gateway using strictly vanilla java.net.HttpURLConnection and manual
 * String-based JSON construction/parsing (ZERO external JSON or HTTP libraries).
 * Reads API_KEY, API_URL, and MODEL from config.txt at runtime.
 */
public class AIHelper {

    public static final String CONFIG_FILE = "config.txt";
    public static final String AI_LOG_FILE = "data/ai_log.txt";
    private static final int CONNECT_TIMEOUT_MS = 6000;
    private static final int READ_TIMEOUT_MS = 12000;

    private String apiKey = "";
    private String apiUrl = "";
    private String model = "";
    private boolean configured = false;

    public AIHelper() {
        loadConfig();
    }

    /**
     * Loads API_KEY, API_URL, and MODEL from config.txt using BufferedReader + FileReader.
     */
    public synchronized void loadConfig() {
        this.apiKey = "";
        this.apiUrl = "";
        this.model = "";
        this.configured = false;

        File cfg = new File(CONFIG_FILE);
        if (!cfg.exists()) {
            return;
        }
        BufferedReader br = null;
        try {
            br = new BufferedReader(new FileReader(cfg));
            String line;
            while ((line = br.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                int eq = trimmed.indexOf('=');
                if (eq > 0) {
                    String k = trimmed.substring(0, eq).trim();
                    String v = trimmed.substring(eq + 1).trim();
                    if (k.equals("API_KEY")) {
                        this.apiKey = v;
                    } else if (k.equals("API_URL")) {
                        this.apiUrl = v;
                    } else if (k.equals("MODEL")) {
                        this.model = v;
                    }
                }
            }
            if (!this.apiKey.isEmpty() && !this.apiKey.contains("PUT_YOUR_")
                    && !this.apiUrl.isEmpty() && !this.model.isEmpty()) {
                this.configured = true;
            }
        } catch (IOException e) {
            this.configured = false;
        } finally {
            if (br != null) {
                try {
                    br.close();
                } catch (IOException e) {
                    // Ignore close error
                }
            }
        }
    }

    /**
     * Refreshes config.txt live so renaming or editing config.txt during a demo
     * updates the status indicator immediately.
     */
    public synchronized boolean isConfigured() {
        loadConfig();
        return this.configured;
    }

    /**
     * Builds a structured, PII-scrubbed crisis prompt for a given CrisisIncident.
     */
    public String buildCrisisPrompt(CrisisIncident inc) {
        String details;
        if (inc instanceof CyberDisruption) {
            CyberDisruption c = (CyberDisruption) inc;
            details = "Affected System: " + c.getAffectedSystem()
                    + ", Suspected Breach: " + (c.isSuspectedBreach() ? "YES" : "NO");
        } else if (inc instanceof UtilityBlackout) {
            UtilityBlackout u = (UtilityBlackout) inc;
            details = "Backup Power Remaining: " + u.getBackupPowerMinutes()
                    + " minutes, People Affected: " + u.getPeopleAffected();
        } else {
            details = "General outage";
        }

        String safeDesc = ContinuityManager.scrubSensitivePII(inc.getDescription());
        return "You are an emergency continuity advisor in Malaysia. "
                + "Respond in exactly 3 short numbered action steps (1., 2., 3.), one step per line, max 110 words. "
                + "Match the language of the summary (English or Bahasa Melayu).\n"
                + "Incident ID: " + inc.getIncId()
                + " | Category: " + inc.getCategoryCode()
                + " | Facility: " + inc.getFacilityName()
                + " | Status: " + inc.getStatus()
                + " | Urgency Score: " + inc.computeUrgencyScore() + "/100"
                + " | " + details
                + " | Summary: " + safeDesc;
    }

    /**
     * Mandatory AI Gateway method. Sends prompt to OpenAI/ILMU-GLM-5.3 compatible
     * chat completions endpoint via HttpURLConnection and returns the parsed reply.
     *
     * @param prompt scrubbed prompt text
     * @return AI-generated response text
     * @throws AIServiceException if unconfigured, offline, HTTP != 200, timeout, or malformed JSON
     */
    public String ask(String prompt) throws AIServiceException {
        loadConfig();
        if (!this.configured) {
            throw new AIServiceException("Local offline mode active (config.txt not configured).");
        }

        String safePrompt = ContinuityManager.scrubSensitivePII(prompt);
        String jsonPayload = "{"
                + "\"model\":\"" + escapeJson(this.model) + "\","
                + "\"messages\":["
                + "{\"role\":\"user\",\"content\":\"" + escapeJson(safePrompt) + "\"}"
                + "],"
                + "\"temperature\":0.3"
                + "}";

        HttpURLConnection conn = null;
        BufferedReader reader = null;
        try {
            URL url = new URL(this.apiUrl);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setRequestProperty("Authorization", "Bearer " + this.apiKey);

            byte[] payloadBytes = jsonPayload.getBytes("UTF-8");
            OutputStream os = conn.getOutputStream();
            os.write(payloadBytes);
            os.flush();
            os.close();

            int status = conn.getResponseCode();
            if (status != 200) {
                throw new AIServiceException("AI endpoint returned HTTP " + status + ".");
            }

            reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder responseSb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                responseSb.append(line);
            }

            String reply = extractContentFromJson(responseSb.toString());
            if (reply == null || reply.trim().isEmpty()) {
                throw new AIServiceException("AI response did not contain a valid text reply.");
            }

            appendAiLog(safePrompt, reply);
            return reply;
        } catch (AIServiceException e) {
            throw e;
        } catch (IOException e) {
            throw new AIServiceException("Network unreachable or request timed out.");
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (IOException e) {
                    // Ignore
                }
            }
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    /**
     * Escapes special characters for valid JSON string literals without external libraries.
     */
    public static String escapeJson(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\') {
                sb.append("\\\\");
            } else if (c == '"') {
                sb.append("\\\"");
            } else if (c == '\n') {
                sb.append("\\n");
            } else if (c == '\r') {
                sb.append("\\r");
            } else if (c == '\t') {
                sb.append("\\t");
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /**
     * Manually parses choices[0].message.content from an OpenAI-compatible JSON response
     * using indexOf(), charAt(), and substring(). Safely rejects "content": null.
     */
    private String extractContentFromJson(String json) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        int searchFrom = 0;
        int choicesIdx = json.indexOf("\"choices\"");
        if (choicesIdx != -1) {
            searchFrom = choicesIdx;
            int msgIdx = json.indexOf("\"message\"", choicesIdx);
            if (msgIdx != -1) {
                searchFrom = msgIdx;
            }
        }

        int keyIdx = json.indexOf("\"content\"", searchFrom);
        if (keyIdx == -1) {
            return null;
        }
        int colonIdx = json.indexOf(':', keyIdx + 9);
        if (colonIdx == -1) {
            return null;
        }

        int valStart = colonIdx + 1;
        while (valStart < json.length() && Character.isWhitespace(json.charAt(valStart))) {
            valStart++;
        }
        // Reject null, numbers, objects, or missing opening quote
        if (valStart >= json.length() || json.charAt(valStart) != '"') {
            return null;
        }

        StringBuilder sb = new StringBuilder();
        boolean escaped = false;
        for (int i = valStart + 1; i < json.length(); i++) {
            char c = json.charAt(i);
            if (escaped) {
                if (c == 'n') {
                    sb.append('\n');
                } else if (c == 't') {
                    sb.append('\t');
                } else if (c == 'r') {
                    sb.append('\r');
                } else if (c == '"') {
                    sb.append('"');
                } else if (c == '\\') {
                    sb.append('\\');
                } else {
                    sb.append(c);
                }
                escaped = false;
            } else if (c == '\\') {
                escaped = true;
            } else if (c == '"') {
                break;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /**
     * Appends every successful AI reply to data/ai_log.txt in append mode.
     */
    private void appendAiLog(String prompt, String reply) {
        File dir = new File("data");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        PrintWriter out = null;
        try {
            out = new PrintWriter(new FileOutputStream(AI_LOG_FILE, true));
            out.println("------------------------------------------------------------");
            out.println("MODEL  : " + this.model);
            out.println("PROMPT : " + prompt.replace('\n', ' '));
            out.println("REPLY  :");
            out.println(reply);
            out.println("------------------------------------------------------------");
        } catch (IOException e) {
            // Non-fatal logging error
        } finally {
            if (out != null) {
                out.close();
            }
        }
    }
}
