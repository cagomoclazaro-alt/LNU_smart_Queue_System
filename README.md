# LNU Smart Queue System

A responsive Java web application for student queue tickets and staff queue operations at the Registrar, Cashier, and OSA offices.

## Features
- Student portal for generating queue tickets
- Office-specific queue numbers and services
- Password-protected staff dashboard
- Call next and complete ticket actions# LNU Smart Queue System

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
| Address | Purpose | Access |
|---|---|---|
| `/` | Get a ticket | Everyone |
| `/display` | Live queue display | Everyone |
| `/staff` | Staff dashboard | Staff login |
| `/report` | Queue report | Staff login |
| `/login` | Staff login | Staff |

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
- Live public queue display (refreshes every 3 seconds)
- Queue reports
- Responsive modern interface for phones and desktops

## Run locally
Requires JDK 21 or newer.

```bash
javac -d out src/*.java
STAFF_PASSWORD='choose-a-long-private-password' java -cp out Main
```

Open `http://localhost:8080`. Staff sign-in is at `/staff/login`.

On Windows PowerShell:

```powershell
$env:STAFF_PASSWORD='choose-a-long-private-password'
java -cp out Main
```

The server reads the port from `PORT` (defaults to 8080).

## Deploy with Docker
Build and run:

```bash
docker build -t lnu-smart-queue .
docker run -p 8080:8080 -e PORT=8080 -e STAFF_PASSWORD='choose-a-long-private-password' lnu-smart-queue
```

For a cloud host such as Render, create a Web Service from this repository, choose Docker, and set the environment variable `STAFF_PASSWORD` to a strong private password. The host supplies `PORT` automatically.

## Important deployment notes
- The staff password must be configured before public deployment. Without it, staff sign-in is intentionally disabled.
- This starter version stores queue data in application memory. Tickets are shared between all visitors while the same server process is running, but are lost when the server restarts and are not yet backed by a persistent database.
- Staff sessions are held in memory and are cleared when the server restarts.
- For reliable school-wide production use, connect a persistent database (for example PostgreSQL), configure backups, and use a single shared application deployment.

## Pages
| Path | Purpose |
|---|---|
| `/` | Student portal / get ticket |
| `/staff/login` | Staff sign-in |
| `/staff` | Protected staff dashboard |
| `/display` | Public live queue display |
| `/report` | Queue report |

## Offices
- Registrar
- Cashier
- OSA
