# LNU Smart Queue System

A responsive Java web application for student queue tickets and staff queue operations at the Registrar, Cashier, and OSA offices.

## Features
- Student portal for generating queue tickets
- Office-specific queue numbers and services
- Password-protected staff dashboard
- Call next and complete ticket actions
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
