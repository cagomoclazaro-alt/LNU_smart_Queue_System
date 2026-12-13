import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class Main {
    static final QueueManager queue = new QueueManager();
    static final List<String> OFFICES = List.of("Registrar", "Cashier", "OSA");
    static final List<String> SERVICES = List.of("Enrollment", "Request Documents", "Payment", "Other");

    // Staff login: set the STAFF_PASSWORD environment variable on the host to change it
        static final String STAFF_PASSWORD = java.util.Objects.requireNonNull(System.getenv("STAFF_PASSWORD"), "Set the STAFF_PASSWORD environment variable");
    static final String SESSION_TOKEN = UUID.randomUUID().toString();

    static boolean isStaff(HttpExchange ex) {
        String c = ex.getRequestHeaders().getFirst("Cookie");
        return c != null && c.contains("staff=" + SESSION_TOKEN);
    }

    static void redirect(HttpExchange ex, String to) throws java.io.IOException {
        ex.getResponseHeaders().add("Location", to);
        ex.sendResponseHeaders(302, -1);
        ex.close();
    }

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"))), 0);

        // Home page: Get Ticket form
          server.createContext("/", ex -> {
        String path = ex.getRequestURI().getPath();
    if (path.equals("/login")) {
      if (ex.getRequestMethod().equalsIgnoreCase("POST")) {
        String body = new String(ex.getRequestBody().readAllBytes());
        String pw = "";
        for (String part : body.split("&")) {
          if (part.startsWith("password=")) pw = java.net.URLDecoder.decode(part.substring(9), java.nio.charset.StandardCharsets.UTF_8);
        }
        if (pw.equals(STAFF_PASSWORD)) {
          ex.getResponseHeaders().add("Set-Cookie", "staff=" + STAFF_PASSWORD + "; Path=/");
          redirect(ex, "/staff");
          return;
        } else {
          send(ex, 200, page("Staff Login", "<p>Wrong password</p><a href='/login'>Try again</a>"));
          return;
        }
      }
      send(ex, 200, page("Staff Login", "<form action='/login' method='post'>Password: <input type='password' name='password'><button>Log in</button></form>"));
      return;
    }
    if (!path.equals("/")) {
      send(ex, 404, page("Not found", "<p>Page not found.</p>"));
      return;
    }
            StringBuilder form = new StringBuilder();
            form.append("<input type='checkbox' id='go' hidden><label for='go' class='start'><span>LNU Smart Queue</span><b>PRESS START</b></label><form action='/get-ticket'>");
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
            if (!isStaff(ex)) { redirect(ex, "/login"); return; }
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
            if (!isStaff(ex)) { redirect(ex, "/login"); return; }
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
            b.append("<p><a href='/report'>View report</a> | <a href='/logout'>Log out</a></p>");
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
                    .replace("<head>", "<head><meta http-equiv='refresh' content='3'><style>html body:not(#x),html body :not(#x){animation:none;}html body,html body h2,html body h3,html body div,html body .ticket h1{animation:none;}</style>");
            send(ex, 200, html);
        });
        // Staff login
        server.createContext("/login", ex -> {
            String err = "";
            if ("POST".equals(ex.getRequestMethod())) {
                String body = new String(ex.getRequestBody().readNBytes(2048), StandardCharsets.UTF_8);
                String pw = parseQuery(body).getOrDefault("password", "");
                if (pw.equals(STAFF_PASSWORD)) {
                    ex.getResponseHeaders().add("Set-Cookie", "staff=" + SESSION_TOKEN + "; Path=/; HttpOnly; SameSite=Lax");
                    redirect(ex, "/staff");
                    return;
                }
                err = "<p><b>Wrong password.</b></p>";
            }
            send(ex, 200, page("Staff Login", err
                + "<form method='post' action='/login'><label>Password</label>"
                + "<input type='password' name='password' required style='width:100%;padding:14px;font-size:18px;margin-top:6px;box-sizing:border-box;'>"
                + "<button type='submit'>Log in</button></form><p><a href='/'>Back to student page</a></p>"));
        });
        server.createContext("/logout", ex -> {
            ex.getResponseHeaders().add("Set-Cookie", "staff=; Path=/; Max-Age=0");
            redirect(ex, "/");
        });
        // App info and icons, so the site can be installed as an app
        server.createContext("/manifest.json", ex -> {
            String json = "{\"id\":\"/\",\"name\":\"LNU Smart Queue System\",\"short_name\":\"LNU Queue\","
                + "\"description\":\"Get a queue ticket for LNU offices.\",\"start_url\":\"/\",\"scope\":\"/\","
                + "\"display\":\"standalone\",\"background_color\":\"#1a3c8f\",\"theme_color\":\"#1a3c8f\","
                + "\"icons\":[{\"src\":\"/icon-192.png\",\"sizes\":\"192x192\",\"type\":\"image/png\"},"
                + "{\"src\":\"/icon-512.png\",\"sizes\":\"512x512\",\"type\":\"image/png\"}]}";
            sendBytes(ex, "application/manifest+json", json.getBytes(StandardCharsets.UTF_8));
        });
        server.createContext("/icon-192.png", ex -> sendBytes(ex, "image/png", icon(192)));
        server.createContext("/icon-512.png", ex -> sendBytes(ex, "image/png", icon(512)));
        server.start();
        System.out.println("Server started on port " + System.getenv().getOrDefault("PORT", "8080"));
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

    static void sendBytes(HttpExchange ex, String type, byte[] bytes) throws java.io.IOException {
        ex.getResponseHeaders().add("Content-Type", type);
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    // Draws a simple yellow ticket on a blue background
    static byte[] icon(int size) throws java.io.IOException {
        var img = new java.awt.image.BufferedImage(size, size, java.awt.image.BufferedImage.TYPE_INT_RGB);
        var g = img.createGraphics();
        g.setColor(new java.awt.Color(0x1a3c8f));
        g.fillRect(0, 0, size, size);
        g.setColor(new java.awt.Color(0xf5b301));
        g.fillRoundRect(size / 5, size * 3 / 10, size * 3 / 5, size * 2 / 5, size / 10, size / 10);
        g.setColor(new java.awt.Color(0x1a3c8f));
        g.fillRect(size * 3 / 10, size * 2 / 5, size * 2 / 5, size / 20);
        g.fillRect(size * 3 / 10, size * 11 / 20, size / 4, size / 20);
        g.dispose();
        var out = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    static String page(String title, String body) {
        return "<!DOCTYPE html><html><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width, initial-scale=1'>"
                + "<title>" + title + "</title>"
                + "<link rel='manifest' href='/manifest.json'><meta name='theme-color' content='#1a3c8f'>"
                + "<link rel='apple-touch-icon' href='/icon-192.png'><style>"
                + "body{font-family:Arial,sans-serif;max-width:480px;margin:30px auto;padding:0 16px;}"
                + "h2{color:#1a3c8f;}"
                + "label{display:block;margin-top:16px;font-weight:bold;}"
                + "select,button{width:100%;padding:14px;font-size:18px;margin-top:6px;}"
                + "button{background:#1a3c8f;color:white;border:none;border-radius:8px;margin-top:24px;}"
                + ".ticket{border:3px dashed #1a3c8f;border-radius:12px;text-align:center;padding:20px;}"
                + ".ticket h1{font-size:56px;margin:8px 0;color:#1a3c8f;}"
                + "body{background:#f2f4f8;color:#1f2937;}h2{background:#1a3c8f;color:#fff;text-align:center;padding:20px;border-radius:14px;border-bottom:6px solid #f5b301;}h3{color:#1a3c8f;}.ticket{background:#fff;border:none;border-top:6px solid #f5b301;border-radius:14px;box-shadow:0 4px 14px rgba(0,0,0,0.10);margin:18px 0;padding:20px;}select{background:#fff;border:1px solid #cbd5e1;border-radius:10px;}button{border-radius:10px;font-weight:bold;cursor:pointer;}li{background:#fff;list-style:none;padding:10px 14px;margin:8px 0;border-radius:8px;border-left:5px solid #1a3c8f;}body{min-height:100vh;background-color:#eef2fb;background-image:radial-gradient(rgba(26,60,143,0.12) 1.5px,transparent 1.5px),linear-gradient(135deg,#dbe6ff 0%,#f7f9ff 50%,#ffefc2 100%);background-size:22px 22px,100% 100%;background-attachment:fixed;}html{min-height:100%;background:linear-gradient(135deg,#0b1f5c 0%,#1a3c8f 55%,#f5b301 100%) fixed;}body{min-height:0;background:#fff;padding:20px 24px 28px;border-radius:20px;box-shadow:0 20px 50px rgba(0,0,0,0.35);}@keyframes fadeUp{from{opacity:0;transform:translateY(20px);}to{opacity:1;transform:translateY(0);}}@keyframes pulse{50%{transform:scale(1.06);}}body{border-top:8px solid #f5b301;animation:fadeUp 0.6s ease;}.ticket{transition:transform 0.2s,box-shadow 0.2s;}.ticket:hover{transform:translateY(-4px);box-shadow:0 12px 24px rgba(26,60,143,0.22);}.ticket h1{animation:pulse 2s infinite;text-shadow:0 4px 10px rgba(26,60,143,0.25);}.ticket b{display:inline-block;background:#fff1bf;color:#0b1f5c;padding:2px 12px;border-radius:20px;}select:hover{border-color:#1a3c8f;}.foot{text-align:center;font-size:12px;color:#64748b;margin-top:24px;border-top:1px solid #e2e8f0;padding-top:12px;}@view-transition{navigation:auto;}@keyframes slideIn{from{opacity:0;transform:translateY(18px);}to{opacity:1;transform:translateY(0);}}body>*{animation:slideIn 0.5s ease backwards;}body>*:nth-child(2){animation-delay:0.1s;}body>*:nth-child(3){animation-delay:0.2s;}body>*:nth-child(4){animation-delay:0.3s;}body>*:nth-child(n+5){animation-delay:0.4s;}button,select,a,li,.ticket{transition:all 0.3s ease;}button:active{transform:scale(0.97);}li:hover{transform:translateX(6px);}@keyframes glow{50%{box-shadow:0 0 28px rgba(245,179,1,0.7);}}body>h2:first-child{animation:slideIn 0.5s ease,glow 3s ease-in-out infinite;}button:hover,select:hover{box-shadow:0 0 18px rgba(245,179,1,0.8);}.ticket:hover{transform:translateY(-4px) scale(1.02);border-top-color:#1a3c8f;}.nav a:hover{transform:translateY(-3px);}@keyframes zoomIn{from{opacity:0;transform:scale(0.7);}to{opacity:1;transform:scale(1);}}@keyframes fromLeft{from{opacity:0;transform:translateX(-40px);}to{opacity:1;transform:translateX(0);}}form>*{animation:fromLeft 0.5s ease backwards;}form>*:nth-child(2){animation-delay:0.1s;}form>*:nth-child(3){animation-delay:0.2s;}form>*:nth-child(4){animation-delay:0.3s;}form>*:nth-child(n+5){animation-delay:0.4s;}.ticket h3,.ticket p{animation:zoomIn 0.5s ease 0.2s backwards;}li{animation:fromLeft 0.5s ease 0.3s backwards;}button:hover{letter-spacing:2px;}body>h2:first-child::before{content:'🎓';display:block;font-size:40px;margin-bottom:6px;}h3{letter-spacing:0.5px;}body>h3{border-bottom:3px solid #f5b301;padding-bottom:8px;}.ticket::before{content:'🎫';display:block;font-size:28px;}.ticket::after{content:'';display:block;height:8px;margin-top:14px;border-radius:8px;background:repeating-linear-gradient(45deg,#1a3c8f 0 12px,#f5b301 12px 24px);}label{color:#1a3c8f;text-transform:uppercase;font-size:13px;letter-spacing:1px;}body label.start{position:fixed;top:0;left:0;right:0;bottom:0;margin:0;z-index:10;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:30px;cursor:pointer;background:linear-gradient(135deg,#0b1f5c,#1a3c8f 55%,#f5b301);color:#fff;font-size:34px;}label.start b{background:#f5b301;color:#0b1f5c;padding:18px 44px;border-radius:50px;font-size:22px;animation:pulse 1.5s infinite;}body #go:checked+label.start{display:none;}@keyframes reveal{from{opacity:0;transform:translateY(40px);}to{opacity:1;transform:translateY(0);}}body label.start{transition:opacity 0.8s ease,transform 0.8s ease,visibility 0.8s;}body #go:checked+label.start{display:flex;opacity:0;transform:scale(1.4);visibility:hidden;pointer-events:none;}body:has(#go:checked) form>*{animation:reveal 0.7s ease 0.4s backwards;}</style></head><body><h2>LNU Smart Queue</h2><h3>" + title + "</h3>"
                + body + "<p class='foot'>LNU Smart Queue System</p></body></html>";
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
