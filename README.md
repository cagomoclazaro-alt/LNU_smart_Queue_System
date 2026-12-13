# LNU Smart Queue System

A web-based queueing system written in Java for the Registrar, Cashier and OSA offices.

## Features
- Students get a queue ticket by office and service (no account needed)
- Staff dashboard to call and complete tickets (password protected)
- Live queue display for a TV monitor
- Report of tickets served, average wait and number waiting (staff only)
- Separate queues for Registrar, Cashier and OSA

## How to Run
```bash
javac -d out src/*.java
java -cp out Main
```
The server starts on port 8080 (or the `PORT` environment variable). Set the staff password with the `STAFF_PASSWORD` environment variable.

## Pages
- `/` : Get a ticket (everyone)
- `/display` : Live queue display (everyone)
- `/staff` : Staff dashboard (staff login)
- `/report` : Queue report (staff login)
- `/login` : Staff login

## Offices
- Registrar
- Cashier
- OSA

## Screenshots
### Get a ticket
<img width="500" alt="Get a ticket" src="https://github.com/user-attachments/assets/450b7031-27ac-4881-9bd2-7fd50caee7f0" />

### Staff dashboard
<img width="500" alt="Staff dashboard" src="https://github.com/user-attachments/assets/fcd0d79f-eb25-4e4f-a2e1-2873b4305e12" />

### Live display
<img width="500" alt="Live display" src="https://github.com/user-attachments/assets/fee6b43f-d6d3-4bb7-b066-6df119b5debc" />

### Report
<img width="500" alt="Report" src="https://github.com/user-attachments/assets/1bf81533-f3ff-4f3b-b1bf-65aa408df2f4" />

## Author
cagomoclazaro-alt
