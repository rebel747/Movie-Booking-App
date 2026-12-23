# Movie Bookings

A movie ticket booking app that never sells the same seat twice. Spring Boot serves both the REST API and the web pages, so it is one project, one deployment and one URL.

**Live demo:** _add your link here_

Stack: Java 21, Spring Boot 4, Spring Security, JPA/Hibernate, MySQL, plain HTML/CSS/JavaScript, Docker.

## The problem

The first version checked that a seat was available and then saved it as blocked. When two users do this together, both read "available" and both get the seat.

Booking now runs in one transaction that starts with `SELECT ... FOR UPDATE` on the chosen seats, in id order. Other users wait for that transaction, read the new status and are turned away.

The three approaches were compared with a small JDBC program: 50 threads, 10 connections, one seat, 100 rounds, MySQL 8.0. It ran the SQL directly, outside this app.

| Approach | Rounds with a double booking | Deadlock errors |
|---|---|---|
| Check, then save (first version) | 100 of 100 | 0 |
| `SERIALIZABLE` isolation | 0 | 368 |
| `SELECT ... FOR UPDATE` (used here) | 0 | 0 |

The "50-user race" page runs the first and last approaches inside the app.

## Run it

With Docker: copy `.env.example` to `.env`, set a password, then run `docker compose up --build` and open http://localhost:8080.

With your own MySQL, in PowerShell:

```powershell
$env:DB_PASSWORD="your-mysql-password"
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```

On macOS or Linux, use `export DB_PASSWORD=...` and `sh mvnw`.

The app creates its own database, `bookmyshow_live`. Tests use `bookmyshow_test`, which is wiped on every run.

## Deploy

On an Ubuntu server with ports 80 and 443 open, and a domain name pointing to it:

```bash
git clone <this repo> movie-bookings
cd movie-bookings
bash deploy.sh your-name.duckdns.org
```

This installs Docker, creates a random database password and starts MySQL, the app and Caddy, which handles HTTPS. To publish changes, run `git pull && bash deploy.sh`.

## API

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/movies` | Movies with upcoming shows |
| GET | `/api/shows/{id}/seats` | Seat map with prices and status |
| POST | `/api/auth/signup`, `/login`, `/guest`, `/logout` | Session login |
| GET | `/api/auth/me` | Current user, or 204 |
| POST | `/api/bookings` | Hold 1 to 6 seats for five minutes |
| GET | `/api/bookings` | My bookings |
| POST | `/api/bookings/{id}/pay` | Mock payment, safe to repeat |
| POST | `/api/bookings/{id}/cancel` | Release a hold |
| POST | `/api/demo/race?locked=true` | 50 users, one seat |

POST requests need the `XSRF-TOKEN` cookie value in an `X-XSRF-TOKEN` header.

## Design choices

- **All or nothing:** if one chosen seat is taken, none are held.
- **Expiry:** a job runs every 10 seconds and releases unpaid holds. It locks the booking first, so it cannot clash with a payment.
- **Server decides:** the user comes from the session and the price from the database, never from the browser.

## Known limits

- Payments are simulated.
- Tables are created by Hibernate. Use Flyway migrations before changing the schema of a live database.
- There is no rate limiting on guest logins, apart from one race running at a time.
