import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class Main {
    static final QueueManager queue = new QueueManager();
    static final List<String> OFFICES = List.of("Registrar", "Cashier", "OSA");
    static final List<String> SERVICES = List.of("Enrollment", "Request Documents", "Payment", "Other");
    static final Set<String> sessions = ConcurrentHashMap.newKeySet();
    static final SecureRandom random = new SecureRandom();
    static final String STAFF_PASSWORD = System.getenv().getOrDefault("STAFF_PASSWORD", "");

    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        HttpServer server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        server.createContext("/", Main::home);
        server.createContext("/get-ticket", Main::getTicket);
        server.createContext("/staff/login", Main::login);
        server.createContext("/staff/logout", Main::logout);
        server.createContext("/staff", Main::staff);
        server.createContext("/display", Main::display);
        server.createContext("/report", Main::report);
        server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
        server.start();
        System.out.println("LNU Smart Queue started on port " + port);
        if (STAFF_PASSWORD.isEmpty()) System.err.println("WARNING: Set STAFF_PASSWORD before public deployment.");
    }

    static void home(HttpExchange ex) throws IOException {
        if (!path(ex).equals("/")) { send(ex,404,layout("Not found","<section class='panel'>Page not found.</section>")); return; }
        StringBuilder opts = new StringBuilder();
        for (String o: OFFICES) opts.append(option(o));
        StringBuilder services = new StringBuilder();
        for (String s: SERVICES) services.append(option(s));
        String body = "<section class='hero'><span class='eyebrow'>LEYTE NORMAL UNIVERSITY</span><h1>Skip the line.<br><em>Keep moving.</em></h1><p>Get your queue number online and follow your place in line.</p><div class='actions'><a class='btn' href='#ticket'>Get a ticket</a><a class='btn secondary' href='/display'>View live queue</a></div></section>"+
          "<section id='ticket' class='panel'><div class='section-head'><div><span class='eyebrow'>STUDENT PORTAL</span><h2>Get your queue ticket</h2></div><span class='pill'>FREE · ONLINE</span></div><form method='post' action='/get-ticket'><label>Choose office</label><select name='office' required>"+opts+"</select><label>What do you need?</label><select name='service' required>"+services+"</select><button class='btn full'>Generate my ticket <span>→</span></button></form></section>"+
          "<section class='quick'><a href='/display'><b>Live queue</b><span>See who's being served →</span></a><a href='/report'><b>Queue report</b><span>View office activity →</span></a></section>";
        send(ex,200,layout("Student Portal",body));
    }

    static void getTicket(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) { redirect(ex,"/"); return; }
        Map<String,String> p = params(ex);
        String office=p.get("office"), service=p.get("service");
        if (!OFFICES.contains(office)||!SERVICES.contains(service)) { send(ex,400,layout("Invalid request","<section class='panel'>Please select a valid office and service. <a href='/'>Try again</a></section>")); return; }
        Ticket t=queue.issueTicket(office,service);
        int ahead=queue.getWaiting(office).size()-1;
        String body="<section class='ticket-view'><span class='eyebrow'>YOUR QUEUE NUMBER</span><div class='number'>"+esc(t.number)+"</div><h2>You're in line!</h2><p>"+esc(office)+" · "+esc(service)+"</p><div class='ahead'><strong>"+ahead+"</strong><span>people ahead of you</span></div><p class='muted'>Keep this page or take a screenshot. Check the live display for updates.</p><a class='btn full' href='/display'>Track the live queue →</a><a class='text-link' href='/'>Back to student portal</a></section>";
        send(ex,200,layout("Ticket " + t.number,body));
    }

    static void login(HttpExchange ex) throws IOException {
        if ("POST".equalsIgnoreCase(ex.getRequestMethod())) {
            Map<String,String> p=params(ex);
            if (!STAFF_PASSWORD.isEmpty() && constantEquals(STAFF_PASSWORD,p.getOrDefault("password",""))) {
                byte[] b=new byte[32]; random.nextBytes(b); String token=Base64.getUrlEncoder().withoutPadding().encodeToString(b); sessions.add(token);
                ex.getResponseHeaders().add("Set-Cookie","lnu_staff="+token+"; Path=/; HttpOnly; SameSite=Lax; Secure"); redirect(ex,"/staff"); return;
            }
            send(ex,401,loginPage("Incorrect password. Please try again.")); return;
        }
        send(ex,200,loginPage(""));
    }
    static String loginPage(String error) { return layout("Staff sign in","<section class='panel login'><span class='eyebrow'>STAFF ACCESS</span><h2>Welcome back</h2><p class='muted'>Sign in to manage your office queue.</p>"+(error.isEmpty()?"":"<p class='error'>"+esc(error)+"</p>")+"<form method='post' action='/staff/login'><label>Staff password</label><input type='password' name='password' required autocomplete='current-password'><button class='btn full'>Sign in securely →</button></form><a class='text-link' href='/'>← Student portal</a></section>"); }

    static void staff(HttpExchange ex) throws IOException {
        if (!authorized(ex)) { redirect(ex,"/staff/login"); return; }
        Map<String,String> p=params(ex); String office=p.getOrDefault("office","Registrar"); if(!OFFICES.contains(office))office="Registrar";
        String message="";
        if ("POST".equalsIgnoreCase(ex.getRequestMethod())) {
            String action=p.get("action");
            if("next".equals(action)){Ticket t=queue.callNext(office);message=t==null?"No students are waiting.":"Now serving "+t.number;}
            if("complete".equals(action)){Ticket t=queue.getNowServing(office);if(t!=null&&queue.complete(t.number))message=t.number+" marked as completed.";}
        }
        Ticket now=queue.getNowServing(office); List<Ticket> waiting=queue.getWaiting(office);
        StringBuilder tabs=new StringBuilder(); for(String o:OFFICES)tabs.append("<a class='tab ").append(o.equals(office)?"active":"").append("' href='/staff?office=").append(enc(o)).append("'>").append(o).append("</a>");
        StringBuilder list=new StringBuilder(); if(waiting.isEmpty())list.append("<p class='empty'>No students waiting right now.</p>"); else for(Ticket t:waiting)list.append("<div class='queue-row'><b>").append(esc(t.number)).append("</b><span>").append(esc(t.service)).append("</span><small>Waiting</small></div>");
        String body="<div class='topline'><div><span class='eyebrow'>STAFF WORKSPACE</span><h1>Queue control</h1></div><form method='post' action='/staff/logout'><button class='btn secondary small'>Sign out</button></form></div><nav class='tabs'>"+tabs+"</nav>"+(message.isEmpty()?"":"<div class='notice'>"+esc(message)+"</div>")+"<section class='now-card'><span class='eyebrow'>NOW SERVING · "+esc(office.toUpperCase())+"</span><div class='number'>"+(now==null?"—":esc(now.number))+"</div><p>"+(now==null?"Ready for the next student":esc(now.service))+"</p><div class='actions'><form method='post' action='/staff'><input type='hidden' name='office' value='"+esc(office)+"'><input type='hidden' name='action' value='next'><button class='btn'>Call next student →</button></form><form method='post' action='/staff'><input type='hidden' name='office' value='"+esc(office)+"'><input type='hidden' name='action' value='complete'><button class='btn secondary'>Complete</button></form></div></section><section class='panel'><div class='section-head'><h2>Waiting list</h2><span class='pill'>"+waiting.size()+" waiting</span></div>"+list+"</section>";
        send(ex,200,layout("Staff Dashboard",body));
    }
    static void logout(HttpExchange ex)throws IOException{String token=cookie(ex,"lnu_staff");sessions.remove(token);ex.getResponseHeaders().add("Set-Cookie","lnu_staff=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax; Secure");redirect(ex,"/staff/login");}

    static void display(HttpExchange ex)throws IOException{
        StringBuilder cards=new StringBuilder(); for(String o:OFFICES){Ticket n=queue.getNowServing(o);List<Ticket>w=queue.getWaiting(o);cards.append("<section class='display-card'><span class='eyebrow'>").append(esc(o.toUpperCase())).append(" OFFICE</span><div class='number'>").append(n==null?"—":esc(n.number)).append("</div><p>NOW SERVING</p><div class='nextline'><b>Next up</b><span>");if(w.isEmpty())cards.append("No one waiting");else for(int i=0;i<Math.min(3,w.size());i++){if(i>0)cards.append(" · ");cards.append(esc(w.get(i).number));}cards.append("</span></div></section>");}
        send(ex,200,layout("Live Queue Display","<div class='topline'><div><span class='eyebrow'>LEYTE NORMAL UNIVERSITY</span><h1>Live queue</h1></div><span class='live'><i></i> LIVE</span></div><div class='display-grid'>"+cards+"</div><p class='muted center'>This display refreshes automatically every 3 seconds.</p><a class='text-link' href='/'>← Student portal</a>").replace("</head>","<meta http-equiv='refresh' content='3'></head>"));
    }
    static void report(HttpExchange ex)throws IOException{StringBuilder b=new StringBuilder("<div class='topline'><div><span class='eyebrow'>OVERVIEW</span><h1>Queue report</h1></div></div><div class='report-grid'>");for(String o:OFFICES){long[]r=queue.getReport(o);b.append("<section class='panel'><h2>").append(esc(o)).append("</h2><div class='metric'><b>").append(r[0]).append("</b><span>Completed</span></div><div class='metric'><b>").append(r[2]).append("</b><span>Waiting now</span></div><p class='muted'>Average wait: ").append(r[1]).append(" seconds</p></section>");}b.append("</div><a class='text-link' href='/'>← Student portal</a>");send(ex,200,layout("Queue Report",b.toString()));}

    static boolean authorized(HttpExchange ex){return sessions.contains(cookie(ex,"lnu_staff"));}
    static String cookie(HttpExchange ex,String name){String h=ex.getRequestHeaders().getFirst("Cookie");if(h==null)return "";for(String c:h.split(";")){String[]v=c.trim().split("=",2);if(v.length==2&&v[0].equals(name))return v[1];}return "";}
    static boolean constantEquals(String a,String b){return java.security.MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8),b.getBytes(StandardCharsets.UTF_8));}
    static String path(HttpExchange ex){return ex.getRequestURI().getPath();}
    static Map<String,String> params(HttpExchange ex)throws IOException{String raw=ex.getRequestURI().getRawQuery();if("POST".equalsIgnoreCase(ex.getRequestMethod()))raw=new String(ex.getRequestBody().readAllBytes(),StandardCharsets.UTF_8);Map<String,String>m=new HashMap<>();if(raw!=null)for(String pair:raw.split("&")){String[]kv=pair.split("=",2);if(kv.length==2)m.put(URLDecoder.decode(kv[0],StandardCharsets.UTF_8),URLDecoder.decode(kv[1],StandardCharsets.UTF_8));}return m;}
    static String option(String s){return "<option value='"+esc(s)+"'>"+esc(s)+"</option>";}
    static String enc(String s){return URLEncoder.encode(s,StandardCharsets.UTF_8);}
    static String esc(String s){return s==null?"":s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;");}
    static void redirect(HttpExchange ex,String to)throws IOException{ex.getResponseHeaders().add("Location",to);ex.sendResponseHeaders(303,-1);ex.close();}
    static void send(HttpExchange ex,int code,String html)throws IOException{byte[]bytes=html.getBytes(StandardCharsets.UTF_8);ex.getResponseHeaders().set("Content-Type","text/html; charset=utf-8");ex.getResponseHeaders().set("X-Content-Type-Options","nosniff");ex.getResponseHeaders().set("X-Frame-Options","DENY");ex.getResponseHeaders().set("Referrer-Policy","same-origin");ex.sendResponseHeaders(code,bytes.length);try(OutputStream os=ex.getResponseBody()){os.write(bytes);}}
    static String layout(String title,String body){return "<!doctype html><html lang='en'><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'><meta name='theme-color' content='#101d3a'><title>"+esc(title)+" · LNU Smart Queue</title><style>"+
      "@import url('https://fonts.googleapis.com/css2?family=DM+Sans:wght@400;500;600;700;800&family=Manrope:wght@500;600;700;800&display=swap');:root{--navy:#101d3a;--blue:#254b91;--gold:#f3bd43;--ink:#17233b;--muted:#718096;--line:#e6ebf2}*{box-sizing:border-box}body{margin:0;background:#f4f6fa;color:var(--ink);font:15px 'DM Sans',Arial,sans-serif}a{color:inherit;text-decoration:none}.wrap{max-width:1080px;margin:auto;padding:28px 22px 56px}.brand{display:flex;align-items:center;gap:12px;margin-bottom:30px}.crest{width:42px;height:42px;border-radius:13px;background:var(--navy);color:var(--gold);display:grid;place-items:center;font-weight:800;font-family:Manrope}.brand b{display:block;font:800 14px Manrope;letter-spacing:.04em}.brand small{color:var(--muted);font-size:11px;letter-spacing:.12em}.hero{background:linear-gradient(120deg,#101d3a,#234b8d);color:white;border-radius:26px;padding:48px;margin-bottom:22px;position:relative;overflow:hidden}.hero:after{content:'LNU';position:absolute;right:24px;bottom:-38px;font:800 150px Manrope;color:#ffffff0c}.eyebrow{font-size:10px;font-weight:800;letter-spacing:.16em;color:#b1c4e8}.hero h1,.topline h1{font:800 clamp(34px,6vw,56px)/1.08 Manrope;margin:14px 0}.hero h1 em{color:var(--gold);font-style:normal}.hero p{color:#d1dced;max-width:470px;line-height:1.7}.actions{display:flex;gap:10px;flex-wrap:wrap;margin-top:24px}.btn{display:inline-flex;align-items:center;justify-content:center;gap:12px;background:var(--blue);color:white;border:0;border-radius:12px;padding:14px 20px;font:700 14px 'DM Sans';cursor:pointer}.hero .btn{background:var(--gold);color:var(--navy)}.btn.secondary{background:#edf1f7;color:var(--navy)}.btn.small{padding:10px 14px}.btn.full{width:100%;margin-top:22px}.panel{background:white;border:1px solid var(--line);border-radius:20px;padding:26px;margin:18px 0;box-shadow:0 8px 28px #17233b08}.section-head,.topline{display:flex;align-items:center;justify-content:space-between;gap:16px}.section-head h2,.panel h2{font:800 21px Manrope;margin:8px 0 18px}.pill{background:#fff5dc;color:#795711;border-radius:30px;padding:7px 12px;font-size:11px;font-weight:800}label{display:block;font-size:12px;font-weight:700;margin:18px 0 8px}select,input{width:100%;padding:14px;border:1px solid #dce3ed;border-radius:11px;background:#fbfcfe;font:15px 'DM Sans';color:var(--ink)}select:focus,input:focus{outline:2px solid #b6c9eb;border-color:var(--blue)}.quick{display:grid;grid-template-columns:1fr 1fr;gap:14px;margin-top:18px}.quick a{background:white;border:1px solid var(--line);border-radius:16px;padding:20px}.quick b,.quick span{display:block}.quick span{font-size:13px;color:var(--muted);margin-top:7px}.ticket-view{text-align:center;max-width:520px;margin:28px auto;background:white;border-radius:24px;padding:34px;box-shadow:0 12px 40px #17233b10}.ticket-view .eyebrow{color:var(--blue)}.number{font:800 clamp(54px,12vw,82px)/1 Manrope;color:var(--blue);margin:20px 0}.ahead{background:#f4f7fc;border-radius:14px;padding:16px;margin:22px 0;display:flex;flex-direction:column}.ahead strong{font:800 30px Manrope}.muted{color:var(--muted);line-height:1.6}.text-link{display:inline-block;color:var(--blue);font-weight:700;font-size:13px;margin-top:18px}.login{max-width:440px;margin:40px auto}.error{background:#fff0f0;color:#a52b2b;padding:10px;border-radius:9px}.topline h1{font-size:34px}.tabs{display:flex;gap:8px;flex-wrap:wrap;margin:20px 0}.tab{padding:10px 16px;border-radius:10px;background:white;border:1px solid var(--line);font-weight:700;font-size:13px}.tab.active{background:var(--navy);color:white}.now-card{background:var(--navy);color:white;border-radius:20px;padding:28px;margin:18px 0}.now-card .number{color:var(--gold)}.now-card p{color:#cbd6e7}.notice{background:#eaf5ef;color:#216442;padding:12px 16px;border-radius:10px}.queue-row{display:flex;align-items:center;gap:12px;padding:14px 0;border-bottom:1px solid var(--line)}.queue-row b{font:800 16px Manrope;color:var(--blue)}.queue-row span{flex:1}.queue-row small{color:#a17a24}.empty{color:var(--muted);padding:12px 0}.display-grid,.report-grid{display:grid;grid-template-columns:repeat(3,1fr);gap:16px}.display-card{background:var(--navy);color:white;border-radius:20px;padding:24px;text-align:center}.display-card .number{color:var(--gold);font-size:clamp(38px,6vw,64px)}.display-card p{font-size:11px;letter-spacing:.14em;color:#bdcbe0}.nextline{border-top:1px solid #ffffff24;padding-top:14px;display:flex;flex-direction:column;gap:7px}.nextline span{color:#d5dfed}.live{font-size:11px;font-weight:800;color:#218653}.live i{display:inline-block;width:8px;height:8px;background:#26b36b;border-radius:50%;margin-right:5px}.metric{display:flex;align-items:baseline;gap:10px;margin:12px 0}.metric b{font:800 30px Manrope;color:var(--blue)}.metric span{color:var(--muted)}.center{text-align:center;margin:24px 0}footer{text-align:center;color:#8994a6;font-size:11px;margin-top:34px}@media(max-width:700px){.wrap{padding:18px 14px 40px}.hero{padding:30px 24px}.display-grid,.report-grid{grid-template-columns:1fr}.quick{grid-template-columns:1fr}.panel{padding:20px}.topline{align-items:flex-start}.now-card .actions form{flex:1}.now-card .btn{width:100%}}"+
      "</style></head><body><main class='wrap'><div class='brand'><div class='crest'>LNU</div><div><b>SMART QUEUE</b><small>LEYTE NORMAL UNIVERSITY</small></div></div>"+body+"<footer>© LNU Smart Queue System · Serving students better</footer></main></body></html>";}
}
