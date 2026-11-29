public class Ticket {
    public String number;
    public String office;
    public String service;
    public String status;
    public long issuedAt;
    public long calledAt;
    public long completedAt;


    public Ticket(String number, String office, String service) {
        this.number = number;
        this.office = office;
        this.service = service;
        this.status = "Waiting";
        this.issuedAt = System.currentTimeMillis();
    }
}