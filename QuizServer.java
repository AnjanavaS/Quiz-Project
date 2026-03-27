import com.sun.net.httpserver.*;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Online Quiz & Evaluation Portal - Backend Server
 * Tech Stack: Core Java + File Handling (.txt / .csv)
 * Run: javac QuizServer.java && java QuizServer
 * Then open http://localhost:8080 in your browser
 */
public class QuizServer {

    static final int PORT = 8080;
    static final String RESULTS_FILE = "results.csv";
    static final int PASS_MARK = 6;
    static final int TOTAL_QUESTIONS = 10;

    public static void main(String[] args) throws IOException {
        // Ensure results file exists with header
        File resultsFile = new File(RESULTS_FILE);
        if (!resultsFile.exists()) {
            try (PrintWriter pw = new PrintWriter(new FileWriter(RESULTS_FILE))) {
                pw.println("Timestamp,StudentID,StudentName,Score,Percentage,Verdict");
            }
        }

        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);

        // Routes
        server.createContext("/",           new StaticHandler());
        server.createContext("/api/login",  new LoginHandler());
        server.createContext("/api/submit", new SubmitHandler());
        server.createContext("/api/results",new ResultsHandler());

        server.setExecutor(null);
        server.start();

        System.out.println("==================================");
        System.out.println("  Quiz Portal Server Started");
        System.out.println("  URL: http://localhost:" + PORT);
        System.out.println("  Results stored in: " + RESULTS_FILE);
        System.out.println("==================================");
    }

    // -------------------------------------------------------
    // Static file handler — serves index.html
    // -------------------------------------------------------
    static class StaticHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange ex) throws IOException {
            File f = new File("index.html");
            if (!f.exists()) {
                String msg = "index.html not found. Place index.html in the same folder as QuizServer.java.";
                sendResponse(ex, 404, "text/plain", msg);
                return;
            }
            byte[] bytes = Files.readAllBytes(f.toPath());
            ex.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
            ex.sendResponseHeaders(200, bytes.length);
            ex.getResponseBody().write(bytes);
            ex.getResponseBody().close();
        }
    }

    // -------------------------------------------------------
    // POST /api/login  — validates student ID + name
    // Body: id=STU001&name=Arjun
    // -------------------------------------------------------
    static class LoginHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange ex) throws IOException {
            if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
                sendResponse(ex, 405, "application/json", "{\"error\":\"Method not allowed\"}");
                return;
            }
            Map<String, String> params = parseBody(ex);
            String id   = params.getOrDefault("id", "").trim();
            String name = params.getOrDefault("name", "").trim();

            if (id.isEmpty() || name.isEmpty()) {
                sendResponse(ex, 400, "application/json",
                    "{\"success\":false,\"message\":\"Student ID and name are required.\"}");
                return;
            }
            // Basic validation: ID must start with letters/digits, name must have at least 2 chars
            if (!id.matches("[A-Za-z0-9]+") || name.length() < 2) {
                sendResponse(ex, 400, "application/json",
                    "{\"success\":false,\"message\":\"Invalid ID or name format.\"}");
                return;
            }

            System.out.println("[LOGIN] ID=" + id + "  Name=" + name);
            sendResponse(ex, 200, "application/json",
                "{\"success\":true,\"message\":\"Login successful\",\"studentId\":\"" + id +
                "\",\"studentName\":\"" + escapeJson(name) + "\"}");
        }
    }

    // -------------------------------------------------------
    // POST /api/submit — evaluates answers, saves result
    // Body: id=STU001&name=Arjun&answers=0,2,1,3,... (comma-separated, -1=skipped)
    // -------------------------------------------------------
    static class SubmitHandler implements HttpHandler {

        // Correct answer index for each question (matches frontend QUESTIONS array)
        static final int[] CORRECT_ANSWERS = {0, 2, 2, 1, 3, 2, 3, 0, 2, 1};

        @Override
        public void handle(HttpExchange ex) throws IOException {
            if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
                sendResponse(ex, 405, "application/json", "{\"error\":\"Method not allowed\"}");
                return;
            }
            Map<String, String> params = parseBody(ex);
            String id      = params.getOrDefault("id", "").trim();
            String name    = params.getOrDefault("name", "").trim();
            String rawAns  = params.getOrDefault("answers", "").trim();

            if (id.isEmpty() || name.isEmpty() || rawAns.isEmpty()) {
                sendResponse(ex, 400, "application/json",
                    "{\"success\":false,\"message\":\"Missing required fields.\"}");
                return;
            }

            // Parse answers
            String[] parts = rawAns.split(",");
            if (parts.length != TOTAL_QUESTIONS) {
                sendResponse(ex, 400, "application/json",
                    "{\"success\":false,\"message\":\"Expected 10 answers.\"}");
                return;
            }

            int[] userAnswers = new int[TOTAL_QUESTIONS];
            for (int i = 0; i < TOTAL_QUESTIONS; i++) {
                try { userAnswers[i] = Integer.parseInt(parts[i].trim()); }
                catch (NumberFormatException e) { userAnswers[i] = -1; }
            }

            // Evaluate
            EvaluationResult result = QuizEvaluator.evaluate(userAnswers, CORRECT_ANSWERS, PASS_MARK);

            // Save to file
            saveResult(id, name, result);

            // Build JSON response
            String json = "{" +
                "\"success\":true," +
                "\"studentId\":\"" + escapeJson(id) + "\"," +
                "\"studentName\":\"" + escapeJson(name) + "\"," +
                "\"score\":" + result.score + "," +
                "\"total\":" + TOTAL_QUESTIONS + "," +
                "\"correct\":" + result.correct + "," +
                "\"wrong\":" + result.wrong + "," +
                "\"skipped\":" + result.skipped + "," +
                "\"percentage\":" + result.percentage + "," +
                "\"verdict\":\"" + result.verdict + "\"" +
                "}";

            System.out.printf("[RESULT] %s (%s) => %d/10 | %s%n", name, id, result.score, result.verdict);
            sendResponse(ex, 200, "application/json", json);
        }

        private void saveResult(String id, String name, EvaluationResult r) {
            String timestamp = LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            String line = String.join(",",
                timestamp,
                id,
                "\"" + name.replace("\"", "\"\"") + "\"",
                String.valueOf(r.score),
                String.valueOf(r.percentage),
                r.verdict
            );
            try (PrintWriter pw = new PrintWriter(new FileWriter(RESULTS_FILE, true))) {
                pw.println(line);
            } catch (IOException e) {
                System.err.println("[ERROR] Could not save result: " + e.getMessage());
            }
        }
    }

    // -------------------------------------------------------
    // GET /api/results — returns all stored results as JSON
    // -------------------------------------------------------
    static class ResultsHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange ex) throws IOException {
            List<String> lines;
            try {
                lines = Files.readAllLines(Paths.get(RESULTS_FILE));
            } catch (IOException e) {
                sendResponse(ex, 500, "application/json", "{\"error\":\"Cannot read results file\"}");
                return;
            }
            // Skip header row
            StringBuilder sb = new StringBuilder("[");
            boolean first = true;
            for (int i = 1; i < lines.size(); i++) {
                String[] cols = lines.get(i).split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)");
                if (cols.length < 6) continue;
                if (!first) sb.append(",");
                sb.append("{")
                  .append("\"timestamp\":\"").append(cols[0]).append("\",")
                  .append("\"studentId\":\"").append(cols[1]).append("\",")
                  .append("\"studentName\":").append(cols[2]).append(",")
                  .append("\"score\":").append(cols[3]).append(",")
                  .append("\"percentage\":").append(cols[4]).append(",")
                  .append("\"verdict\":\"").append(cols[5]).append("\"")
                  .append("}");
                first = false;
            }
            sb.append("]");
            sendResponse(ex, 200, "application/json", sb.toString());
        }
    }

    // -------------------------------------------------------
    // Helpers
    // -------------------------------------------------------
    static void sendResponse(HttpExchange ex, int code, String contentType, String body)
            throws IOException {
        byte[] bytes = body.getBytes("UTF-8");
        ex.getResponseHeaders().set("Content-Type", contentType + "; charset=utf-8");
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        ex.sendResponseHeaders(code, bytes.length);
        OutputStream os = ex.getResponseBody();
        os.write(bytes);
        os.close();
    }

    static Map<String, String> parseBody(HttpExchange ex) throws IOException {
        String body = new String(ex.getRequestBody().readAllBytes(), "UTF-8");
        Map<String, String> map = new LinkedHashMap<>();
        for (String pair : body.split("&")) {
            String[] kv = pair.split("=", 2);
            if (kv.length == 2) {
                map.put(decode(kv[0]), decode(kv[1]));
            }
        }
        return map;
    }

    static String decode(String s) {
        try { return java.net.URLDecoder.decode(s, "UTF-8"); }
        catch (Exception e) { return s; }
    }

    static String escapeJson(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
