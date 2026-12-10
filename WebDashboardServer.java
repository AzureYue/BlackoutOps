package blackoutops;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.util.Scanner;

/**
 * Zero-dependency local HTTP server powered by standard JDK HttpServer.
 * Serves web/dashboard.html and JSON endpoints delegating directly to
 * ContinuityManager and AIHelper (ZERO lambdas, ZERO Collections, ZERO external JSON libraries).
 */
public class WebDashboardServer {

    private final ContinuityManager mgr;
    private final AIHelper ai;
    private HttpServer server;

    public WebDashboardServer(ContinuityManager mgr, AIHelper ai) {
        this.mgr = mgr;
        this.ai = ai;
    }

    public void start(int port) throws IOException {
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        this.server.createContext("/", new RootHandler());
        this.server.createContext("/api/operators", new OperatorsHandler());
        this.server.createContext("/api/incidents", new IncidentsHandler());
        this.server.createContext("/api/search", new SearchHandler());
        this.server.createContext("/api/sop", new SopHandler());
        this.server.createContext("/api/contain", new ContainHandler());
        this.server.createContext("/api/escalate", new EscalateHandler());
        this.server.createContext("/api/delete", new DeleteHandler());
        this.server.createContext("/api/export", new ExportHandler());
        this.server.createContext("/api/ailog", new AiLogHandler());
        this.server.setExecutor(null);
        this.server.start();
    }

    public void stop() {
        if (this.server != null) {
            this.server.stop(0);
        }
    }

    private static String readBody(HttpExchange ex) throws IOException {
        BufferedReader br = new BufferedReader(new InputStreamReader(ex.getRequestBody(), "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = br.readLine()) != null) {
            sb.append(line);
        }
        br.close();
        return sb.toString();
    }

    private static String getParam(String queryOrBody, String key) {
        if (queryOrBody == null || queryOrBody.isEmpty()) {
            return "";
        }
        String[] pairs = queryOrBody.split("&");
        for (int i = 0; i < pairs.length; i++) {
            int eq = pairs[i].indexOf('=');
            if (eq > 0) {
                String k = pairs[i].substring(0, eq).trim();
                String v = pairs[i].substring(eq + 1);
                if (k.equals(key)) {
                    try {
                        return URLDecoder.decode(v, "UTF-8");
                    } catch (Exception e) {
                        return v;
                    }
                }
            }
        }
        return "";
    }

    private static void sendResponse(HttpExchange ex, int status, String contentType, String body) throws IOException {
        byte[] bytes = body.getBytes("UTF-8");
        ex.getResponseHeaders().set("Content-Type", contentType + "; charset=UTF-8");
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(status, bytes.length);
        OutputStream os = ex.getResponseBody();
        os.write(bytes);
        os.close();
    }

    private static void appendIncidentJson(StringBuilder sb, CrisisIncident inc) {
        sb.append("{");
        sb.append("\"incId\":\"").append(AIHelper.escapeJson(inc.getIncId())).append("\",");
        sb.append("\"category\":\"").append(AIHelper.escapeJson(inc.getCategoryCode())).append("\",");
        sb.append("\"facilityName\":\"").append(AIHelper.escapeJson(inc.getFacilityName())).append("\",");
        sb.append("\"timestamp\":\"").append(AIHelper.escapeJson(inc.getTimestamp())).append("\",");
        sb.append("\"description\":\"").append(AIHelper.escapeJson(inc.getDescription())).append("\",");
        sb.append("\"status\":\"").append(AIHelper.escapeJson(inc.getStatus())).append("\",");
        sb.append("\"baseSeverity\":").append(inc.getBaseSeverity()).append(",");
        sb.append("\"urgencyScore\":").append(inc.computeUrgencyScore()).append(",");
        sb.append("\"containmentNote\":\"").append(AIHelper.escapeJson(inc.getContainmentNote())).append("\",");
        sb.append("\"fallbackSop\":\"").append(AIHelper.escapeJson(inc.getFallbackSOP())).append("\",");
        if (inc instanceof CyberDisruption) {
            CyberDisruption c = (CyberDisruption) inc;
            sb.append("\"affectedSystem\":\"").append(AIHelper.escapeJson(c.getAffectedSystem())).append("\",");
            sb.append("\"suspectedBreach\":").append(c.isSuspectedBreach()).append(",");
            sb.append("\"extra\":\"").append(AIHelper.escapeJson(c.getAffectedSystem()
                    + (c.isSuspectedBreach() ? " · Breach Suspected" : ""))).append("\"");
        } else if (inc instanceof UtilityBlackout) {
            UtilityBlackout u = (UtilityBlackout) inc;
            sb.append("\"backupPowerMinutes\":").append(u.getBackupPowerMinutes()).append(",");
            sb.append("\"peopleAffected\":").append(u.getPeopleAffected()).append(",");
            sb.append("\"extra\":\"").append(u.getBackupPowerMinutes())
                    .append("m backup · ").append(u.getPeopleAffected()).append(" people\"");
        } else {
            sb.append("\"extra\":\"\"");
        }
        sb.append("}");
    }

    private CrisisCommander requireCommander(String staffId) {
        Operator op = mgr.findOperatorById(staffId);
        if (op instanceof CrisisCommander) {
            return (CrisisCommander) op;
        }
        return null;
    }

    private class RootHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange ex) throws IOException {
            File htmlFile = new File("web/dashboard.html");
            if (!htmlFile.exists()) {
                sendResponse(ex, 404, "text/plain", "web/dashboard.html not found.");
                return;
            }
            FileInputStream fis = new FileInputStream(htmlFile);
            byte[] data = new byte[(int) htmlFile.length()];
            int offset = 0;
            int read;
            while (offset < data.length && (read = fis.read(data, offset, data.length - offset)) != -1) {
                offset += read;
            }
            fis.close();
            ex.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
            ex.sendResponseHeaders(200, data.length);
            OutputStream os = ex.getResponseBody();
            os.write(data);
            os.close();
        }
    }

    private class OperatorsHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange ex) throws IOException {
            StringBuilder sb = new StringBuilder();
            sb.append("{\"operators\":[");
            synchronized (mgr) {
                Operator[] ops = mgr.getOperators();
                int count = mgr.getOperatorCount();
                for (int i = 0; i < count; i++) {
                    Operator op = ops[i];
                    if (i > 0) {
                        sb.append(",");
                    }
                    String detail = "";
                    if (op instanceof DutyResponder) {
                        detail = ((DutyResponder) op).getShiftCode();
                    } else if (op instanceof CrisisCommander) {
                        detail = "Level " + ((CrisisCommander) op).getClearanceLevel();
                    }
                    sb.append("{");
                    sb.append("\"staffId\":\"").append(AIHelper.escapeJson(op.getStaffId())).append("\",");
                    sb.append("\"name\":\"").append(AIHelper.escapeJson(op.getName())).append("\",");
                    sb.append("\"facilityStation\":\"").append(AIHelper.escapeJson(op.getFacilityStation())).append("\",");
                    sb.append("\"role\":\"").append(AIHelper.escapeJson(op.getRole())).append("\",");
                    sb.append("\"detail\":\"").append(AIHelper.escapeJson(detail)).append("\"");
                    sb.append("}");
                }
            }
            sb.append("]}");
            sendResponse(ex, 200, "application/json", sb.toString());
        }
    }

    private class IncidentsHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange ex) throws IOException {
            String method = ex.getRequestMethod();
            if (method.equalsIgnoreCase("GET")) {
                StringBuilder sb = new StringBuilder();
                synchronized (mgr) {
                    mgr.bubbleSortByUrgencyDesc();
                    CrisisIncident[] q = mgr.getQueue();
                    int count = mgr.getQueueCount();
                    int[][] m = mgr.buildAnalyticsMatrix();

                    sb.append("{\"aiConfigured\":").append(ai.isConfigured());
                    sb.append(",\"matrix\":[[")
                            .append(m[0][0]).append(",").append(m[0][1]).append(",").append(m[0][2]).append("],[")
                            .append(m[1][0]).append(",").append(m[1][1]).append(",").append(m[1][2]).append("]]");
                    sb.append(",\"incidents\":[");
                    for (int i = 0; i < count; i++) {
                        if (i > 0) {
                            sb.append(",");
                        }
                        appendIncidentJson(sb, q[i]);
                    }
                    sb.append("]}");
                }
                sendResponse(ex, 200, "application/json", sb.toString());
            } else if (method.equalsIgnoreCase("POST")) {
                String body = readBody(ex);
                String type = getParam(body, "type").toUpperCase();
                String facility = getParam(body, "facilityName");
                String timestamp = getParam(body, "timestamp");
                String desc = getParam(body, "description");
                int severity = 3;
                try {
                    severity = Integer.parseInt(getParam(body, "baseSeverity"));
                } catch (NumberFormatException e) {
                    severity = 3;
                }
                if (timestamp.isEmpty()) {
                    timestamp = ConsoleUI.currentTimestamp();
                }

                String incId = mgr.generateNextIncidentId();
                CrisisIncident inc;
                if (type.equals("CYBER")) {
                    String sys = getParam(body, "affectedSystem");
                    boolean breach = getParam(body, "suspectedBreach").equalsIgnoreCase("true");
                    inc = new CyberDisruption(incId, facility, timestamp, desc, "OPEN", severity, "", sys, breach);
                } else {
                    int mins = 60;
                    int pax = 20;
                    try {
                        mins = Integer.parseInt(getParam(body, "backupPowerMinutes"));
                        pax = Integer.parseInt(getParam(body, "peopleAffected"));
                    } catch (NumberFormatException e) {
                        mins = 60;
                        pax = 20;
                    }
                    inc = new UtilityBlackout(incId, facility, timestamp, desc, "OPEN", severity, "", mins, pax);
                }

                try {
                    String alert = mgr.addIncident(inc);
                    mgr.saveIncidents();
                    String resp = "{\"ok\":true,\"incId\":\"" + AIHelper.escapeJson(inc.getIncId())
                            + "\",\"alert\":\"" + AIHelper.escapeJson(alert) + "\"}";
                    sendResponse(ex, 200, "application/json", resp);
                } catch (BusinessRuleException e) {
                    String resp = "{\"ok\":false,\"error\":\"" + AIHelper.escapeJson(e.getMessage()) + "\"}";
                    sendResponse(ex, 400, "application/json", resp);
                }
            } else {
                sendResponse(ex, 405, "application/json", "{\"error\":\"Method not allowed\"}");
            }
        }
    }

    private class SearchHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange ex) throws IOException {
            String query = ex.getRequestURI().getRawQuery();
            String mode = getParam(query, "mode");
            String q = getParam(query, "q");
            boolean activeOnly = getParam(query, "activeOnly").equalsIgnoreCase("true");

            StringBuilder sb = new StringBuilder();
            sb.append("{\"mode\":\"").append(AIHelper.escapeJson(mode.isEmpty() ? "linear" : mode))
                    .append("\",\"results\":[");
            synchronized (mgr) {
                if (mode.equalsIgnoreCase("binary")) {
                    mgr.bubbleSortByIdAsc();
                    int idx = mgr.binarySearchById(q);
                    CrisisIncident found = (idx != -1) ? mgr.getQueue()[idx] : null;
                    mgr.bubbleSortByUrgencyDesc();
                    if (found != null) {
                        appendIncidentJson(sb, found);
                    }
                } else {
                    CrisisIncident[] matches = mgr.searchIncident(q, activeOnly);
                    for (int i = 0; i < matches.length; i++) {
                        if (i > 0) {
                            sb.append(",");
                        }
                        appendIncidentJson(sb, matches[i]);
                    }
                }
            }
            sb.append("]}");
            sendResponse(ex, 200, "application/json", sb.toString());
        }
    }

    private class SopHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange ex) throws IOException {
            String body = readBody(ex);
            String incId = getParam(body, "incId");
            CrisisIncident inc = mgr.searchIncident(incId);
            if (inc == null) {
                sendResponse(ex, 404, "application/json", "{\"error\":\"Incident not found\"}");
                return;
            }
            String prompt = ai.buildCrisisPrompt(inc);
            try {
                String plan = ai.ask(prompt);
                String resp = "{\"mode\":\"ONLINE_AI\",\"reason\":\"Connected\",\"sop\":\""
                        + AIHelper.escapeJson(plan) + "\"}";
                sendResponse(ex, 200, "application/json", resp);
            } catch (AIServiceException e) {
                String resp = "{\"mode\":\"OFFLINE_FALLBACK\",\"reason\":\""
                        + AIHelper.escapeJson(e.getMessage()) + "\",\"sop\":\""
                        + AIHelper.escapeJson(inc.getFallbackSOP()) + "\"}";
                sendResponse(ex, 200, "application/json", resp);
            }
        }
    }

    private class ContainHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange ex) throws IOException {
            String body = readBody(ex);
            String staffId = getParam(body, "staffId");
            String incId = getParam(body, "incId");
            String note = getParam(body, "note");
            Operator op = mgr.findOperatorById(staffId);
            String verifiedBy = (op != null) ? (op.getStaffId() + " " + op.getName()) : staffId;
            try {
                mgr.markIncidentContained(incId, note, verifiedBy);
                mgr.saveIncidents();
                sendResponse(ex, 200, "application/json", "{\"ok\":true}");
            } catch (BusinessRuleException e) {
                sendResponse(ex, 400, "application/json",
                        "{\"ok\":false,\"error\":\"" + AIHelper.escapeJson(e.getMessage()) + "\"}");
            }
        }
    }

    private class EscalateHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange ex) throws IOException {
            String body = readBody(ex);
            String staffId = getParam(body, "staffId");
            String incId = getParam(body, "incId");
            if (requireCommander(staffId) == null) {
                sendResponse(ex, 403, "application/json",
                        "{\"ok\":false,\"error\":\"Commander clearance required to manually escalate.\"}");
                return;
            }
            try {
                mgr.escalateIncident(incId);
                mgr.saveIncidents();
                sendResponse(ex, 200, "application/json", "{\"ok\":true}");
            } catch (BusinessRuleException e) {
                sendResponse(ex, 400, "application/json",
                        "{\"ok\":false,\"error\":\"" + AIHelper.escapeJson(e.getMessage()) + "\"}");
            }
        }
    }

    private class DeleteHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange ex) throws IOException {
            String body = readBody(ex);
            String staffId = getParam(body, "staffId");
            String incId = getParam(body, "incId");
            if (requireCommander(staffId) == null) {
                sendResponse(ex, 403, "application/json",
                        "{\"ok\":false,\"error\":\"Commander clearance required to archive records.\"}");
                return;
            }
            try {
                mgr.deleteIncidentById(incId);
                mgr.saveIncidents();
                sendResponse(ex, 200, "application/json", "{\"ok\":true}");
            } catch (BusinessRuleException e) {
                sendResponse(ex, 400, "application/json",
                        "{\"ok\":false,\"error\":\"" + AIHelper.escapeJson(e.getMessage()) + "\"}");
            }
        }
    }

    private class ExportHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange ex) throws IOException {
            String body = readBody(ex);
            String staffId = getParam(body, "staffId");
            CrisisCommander cmd = requireCommander(staffId);
            if (cmd == null) {
                sendResponse(ex, 403, "text/plain", "Commander clearance required to export shift handover.");
                return;
            }
            String report = mgr.exportHandoverReport(cmd.getName() + " (" + cmd.getStaffId() + ")");
            sendResponse(ex, 200, "text/plain", report);
        }
    }

    private class AiLogHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange ex) throws IOException {
            String query = ex.getRequestURI().getRawQuery();
            String staffId = getParam(query, "staffId");
            if (requireCommander(staffId) == null) {
                sendResponse(ex, 403, "text/plain", "Commander clearance required to view AI audit log.");
                return;
            }
            File f = new File(AIHelper.AI_LOG_FILE);
            if (!f.exists()) {
                sendResponse(ex, 200, "text/plain", "No online AI plans logged yet.");
                return;
            }
            StringBuilder sb = new StringBuilder();
            Scanner sc = null;
            try {
                sc = new Scanner(new FileInputStream(f));
                while (sc.hasNextLine()) {
                    sb.append(sc.nextLine()).append("\n");
                }
            } catch (FileNotFoundException e) {
                sb.append("Unable to read data/ai_log.txt.");
            } finally {
                if (sc != null) {
                    sc.close();
                }
            }
            String out = sb.toString().trim();
            sendResponse(ex, 200, "text/plain", out.isEmpty() ? "AI audit log is empty." : out);
        }
    }
}
