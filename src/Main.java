import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Main {
    static final QueueManager queue = new QueueManager();
    static final List<String> OFFICES = List.of("Registrar", "Cashier", "OSA");
    static final List<String> SERVICES = List.of("Enrollment", "Request Documents", "Payment", "Other");

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);

        // Home page: Get Ticket form
        server.createContext("/", ex -> {
            if (!ex.getRequestURI().getPath().equals("/")) {
                send(ex, 404, page("Not found", "<p>Page not found.</p>"));
                return;
            }
            StringBuilder form = new StringBuilder();
            form.append("<form action='/get-ticket'>");
            form.append("<label>Office</label><select name='office'>");
            for (String o : OFFICES) form.append("<option>").append(o).append("</option>");
            form.append("</select>");
            form.append("<label>Service</label><select name='service'>");
            for (String s : SERVICES) form.append("<option>").append(s).append("</option>");
            form.append("</select>");
            form.append("<button type='submit'>Get Ticket</button></form>");
            send(ex, 200, page("Get a Queue Ticket", form.toString()));
        });
        // Report page: numbers for each office
        server.createContext("/report", ex -> {
            StringBuilder body = new StringBuilder();
            for (String office : OFFICES) {
                long[] r = queue.getReport(office);
                body.append("<div class='ticket'>")
                    .append("<h3>").append(office).append("</h3>")
                    .append("<p>Served: <b>").append(r[0]).append("</b></p>")
                    .append("<p>Average wait: <b>").append(r[1]).append(" seconds</b></p>")
                    .append("<p>Waiting now: <b>").append(r[2]).append("</b></p>")
                    .append("</div>");
            }
            send(ex, 200, page("Report", body.toString()));
        });
        // Issues the ticket
        server.createContext("/get-ticket", ex -> {
            Map<String, String> q = parseQuery(ex.getRequestURI().getRawQuery());
            String office = q.get("office");
            String service = q.get("service");
            if (!OFFICES.contains(office) || !SERVICES.contains(service)) {
                send(ex, 400, page("Error", "<p>Invalid office or service.</p><a href='/'>Back</a>"));
                return;
            }
            Ticket t = queue.issueTicket(office, service);
            int ahead = queue.getWaiting(office).size() - 1;
            String body = "<div class='ticket'>"
                    + "<p>Your queue number</p>"
                    + "<h1>" + t.number + "</h1>"
                    + "<p>" + office + " - " + service + "</p>"
                    + "<p>People ahead of you: <b>" + ahead + "</b></p>"
                    + "</div>"
                    + "<p>Please take a screenshot of this ticket.</p>"
                    + "<a href='/'>Get another ticket</a>";
            send(ex, 200, page("Ticket Issued", body));
        });
        server.createContext("/staff", ex -> {
            Map<String, String> q = parseQuery(ex.getRequestURI().getRawQuery());
            String office = q.getOrDefault("office", "Registrar");
            if (!OFFICES.contains(office)) office = "Registrar";
            String action = q.get("action");
            String message = "";

            if ("next".equals(action)) {
                Ticket t = queue.callNext(office);
                message = (t == null) ? "No one is waiting." : "Now serving " + t.number;
            } else if ("complete".equals(action)) {
                Ticket serving = queue.getNowServing(office);
                if (serving != null && queue.complete(serving.number)) {
                    message = serving.number + " completed.";
                }
            }

            Ticket now = queue.getNowServing(office);
            List<Ticket> waiting = queue.getWaiting(office);

            StringBuilder b = new StringBuilder();
            b.append("<form action='/staff'><label>Office</label><select name='office' onchange='this.form.submit()'>");
            for (String o : OFFICES) {
                b.append("<option").append(o.equals(office) ? " selected" : "").append(">").append(o).append("</option>");
            }
            b.append("</select></form>");
            if (!message.isEmpty()) b.append("<p><b>").append(message).append("</b></p>");
            b.append("<div class='ticket'><p>Now Serving</p><h1>")
             .append(now == null ? "---" : now.number).append("</h1></div>");
            b.append("<p>Waiting: <b>").append(waiting.size()).append("</b></p>");
            b.append("<ul>");
            for (Ticket t : waiting) b.append("<li>").append(t.number).append(" - ").append(t.service).append("</li>");
            b.append("</ul>");
            b.append("<a href='/staff?office=").append(office).append("&action=next'><button type='button'>Call Next</button></a>");
            b.append("<a href='/staff?office=").append(office).append("&action=complete'><button type='button'>Complete</button></a>");
            send(ex, 200, page("Staff Dashboard", b.toString()));
        });
        // Live display for the TV monitor
        server.createContext("/display", ex -> {
            StringBuilder b = new StringBuilder();
            for (String o : OFFICES) {
                Ticket now = queue.getNowServing(o);
                List<Ticket> waiting = queue.getWaiting(o);
                b.append("<div class='ticket'><h3>").append(o).append("</h3>");
                b.append("<p>Now Serving</p><h1>").append(now == null ? "---" : now.number).append("</h1>");
                b.append("<p>Next in line: ");
                if (waiting.isEmpty()) {
                    b.append("none");
                } else {
                    for (int i = 0; i < Math.min(3, waiting.size()); i++) {
                        if (i > 0) b.append(", ");
                        b.append(waiting.get(i).number);
                    }
                }
                b.append("</p></div><br>");
            }
            String html = page("Live Queue Display", b.toString())
                    .replace("<head>", "<head><meta http-equiv='refresh' content='3'>");
            send(ex, 200, html);
        });
        server.start();
        System.out.println("Server started on port 8080");
    }

    static Map<String, String> parseQuery(String raw) {
        Map<String, String> map = new HashMap<>();
        if (raw == null) return map;
        for (String pair : raw.split("&")) {
            String[] kv = pair.split("=", 2);
            if (kv.length == 2) {
                map.put(URLDecoder.decode(kv[0], StandardCharsets.UTF_8),
                        URLDecoder.decode(kv[1], StandardCharsets.UTF_8));
            }
        }
        return map;
    }

    static String page(String title, String body) {
        return "<!DOCTYPE html><html><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width, initial-scale=1'>"
                + "<title>" + title + "</title><style>"
                + "body{font-family:Arial,sans-serif;max-width:480px;margin:30px auto;padding:0 16px;}"
                + "h2{color:#1a3c8f;}"
                + "label{display:block;margin-top:16px;font-weight:bold;}"
                + "select,button{width:100%;padding:14px;font-size:18px;margin-top:6px;}"
                + "button{background:#1a3c8f;color:white;border:none;border-radius:8px;margin-top:24px;}"
                + ".ticket{border:3px dashed #1a3c8f;border-radius:12px;text-align:center;padding:20px;}"
                + ".ticket h1{font-size:56px;margin:8px 0;color:#1a3c8f;}"
                + "</style></head><body><h2>LNU Smart Queue</h2><h3>" + title + "</h3>"
                + body + "</body></html>";
    }

    static void send(HttpExchange ex, int code, String html) throws java.io.IOException {
        byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "text/html; charset=utf-8");
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }
}