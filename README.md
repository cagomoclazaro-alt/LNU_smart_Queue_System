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
| Address |
