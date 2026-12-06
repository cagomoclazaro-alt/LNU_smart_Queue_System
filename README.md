# LNU Smart Queue System

A web-based queueing system written in Java for the Registrar, Cashier and OSA offices.

## Features
- Get a queue ticket by office and service
- Staff dashboard to call and complete tickets
- Live queue display
- Report of tickets served, average wait and number waiting

## How to Run
```bash
javac -d out src/*.java
java -cp out Main
```
The server starts on port 8080.

## Pages
| Address | Purpose |
|---|---|
| `/` | Get a ticket |
| `/staff` | Staff dashboard |
| `/display` | Queue display |
| `/report` | Queue report |

## Offices
- Registrar
- Cashier
- OSA

## Author
cagomoclazaro-alt
