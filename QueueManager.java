import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class QueueManager {
    private final List<Ticket> tickets = new ArrayList<>();
    private final Map<String, Integer> counters = new HashMap<>();

    private String prefixOf(String office) {
        switch (office) {
            case "Registrar": return "REG";
            case "Cashier": return "CSH";
            case "OSA": return "OSA";
            default: return "GEN";
        }
    }

    // Student gets a new ticket
    public synchronized Ticket issueTicket(String office, String service) {
        String prefix = prefixOf(office);
        int next = counters.getOrDefault(prefix, 0) + 1;
        counters.put(prefix, next);
        String number = String.format("%s-%03d", prefix, next);
        Ticket t = new Ticket(number, office, service);
        tickets.add(t);
        return t;
    }

    // Staff clicks "Call Next": picks the oldest Waiting ticket
    public synchronized Ticket callNext(String office) {
        for (Ticket t : tickets) {
            if (t.office.equals(office) && t.status.equals("Waiting")) {
                t.status = "Serving";
                t.calledAt = System.currentTimeMillis();
                return t;
            }
        }
        return null;
    }

    // Staff clicks "Complete"
    public synchronized boolean complete(String number) {
        for (Ticket t : tickets) {
            if (t.number.equals(number) && t.status.equals("Serving")) {
                t.status = "Completed";
                t.completedAt = System.currentTimeMillis();
                return true;
            }
        }
        return false;
    }

    // All tickets still waiting in one office
    public synchronized List<Ticket> getWaiting(String office) {
        List<Ticket> result = new ArrayList<>();
        for (Ticket t : tickets) {
            if (t.office.equals(office) && t.status.equals("Waiting")) {
                result.add(t);
            }
        }
        return result;
    }

    // The ticket currently being served in one office
    public synchronized Ticket getNowServing(String office) {
        for (Ticket t : tickets) {
            if (t.office.equals(office) && t.status.equals("Serving")) {
                return t;
            }
        }
        return null;
    }   
// Report numbers for one office: [served, averageWaitSeconds, waitingNow]
    public synchronized long[] getReport(String office) {
        long served = 0;
        long totalWaitMs = 0;
        long waitingNow = 0;
        for (Ticket t : tickets) {
            if (!t.office.equals(office)) continue;
            if (t.status.equals("Completed")) {
                served++;
                totalWaitMs += (t.calledAt - t.issuedAt);
            } else if (t.status.equals("Waiting")) {
                waitingNow++;
            }
        }
        long avgSeconds = (served == 0) ? 0 : (totalWaitMs / served) / 1000;
        return new long[] { served, avgSeconds, waitingNow };
    }
}    