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

## Screenshots
### Get a ticket
<img width="877" height="793" alt="image" src="https://github.com/user-attachments/assets/450b7031-27ac-4881-9bd2-7fd50caee7f0" />


### Staff dashboard
<img width="968" height="882" alt="image" src="https://github.com/user-attachments/assets/fcd0d79f-eb25-4e4f-a2e1-2873b4305e12" />

### Live display
<img width="787" height="898" alt="image" src="https://github.com/user-attachments/assets/fee6b43f-d6d3-4bb7-b066-6df119b5debc" />

### Report
<img width="735" height="908" alt="image" src="https://github.com/user-attachments/assets/1bf81533-f3ff-4f3b-b1bf-65aa408df2f4" />




