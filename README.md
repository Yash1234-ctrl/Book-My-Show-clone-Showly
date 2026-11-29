# Showly

Showly is a movie discovery and ticket booking application with a Java 17 / Spring Boot REST API, MongoDB persistence, and a React/Vite frontend.

## Architecture

- `backend/`: Spring Boot 3 API, layered as controllers, services, MongoDB repositories, DTOs, security, and scheduled jobs.
- `frontend/`: React SPA built with Vite, React Router, Axios, and Tailwind CSS.
- `docker-compose.yml`: local MongoDB, API, and Nginx-served SPA.
- MongoDB collections are `users`, `movies`, `theatres`, `shows`, `show_seats`, and `bookings`.
- The API exposes OpenAPI JSON at `/api-docs` and Swagger UI at `/swagger-ui.html`.

## Requirements

- Java 17
- Maven 3.9+
- Node.js 20 and npm
- MongoDB 7 (or Docker Compose)

## Run locally

Start MongoDB on `localhost:27017`, copy `backend/.env.example` to `backend/.env`, and set a
strong `JWT_SECRET` and unique seed-account passwords. In PowerShell, from the repository root:

```powershell
.\start-backend.ps1
```

The default `local` profile uses `mongodb://localhost:27017/showly`. To use Atlas, set
`SPRING_PROFILES_ACTIVE=atlas` in `backend/.env` and set `MONGODB_URI` to an Atlas URI whose
database path is `/showly`. The backend logs only the active profile and MongoDB host if the
connection fails. It remains available so `GET /api/health` can report `{"status":"DOWN"}`;
database-backed routes require MongoDB to be reachable.

At startup, the seeder creates missing seed accounts and upserts the six catalog movies, removes
the three obsolete demo movies and their shows/seats, ensures three theatres and seven days of
shows/seats, and logs collection counts. It never deletes users or bookings. Existing non-empty
poster URLs are preserved. Set `OMDB_API_KEY` to enable optional poster lookup for movies with
empty poster URLs.

Verify the API after startup:

```powershell
Invoke-RestMethod http://localhost:8080/api/health
Invoke-RestMethod 'http://localhost:8080/api/movies?page=0&size=50'
```

Health should report `UP` when MongoDB responds to a ping. After changing seed data, restart the
backend. For Docker Compose, rebuild and recreate it with `docker compose up --build`.

In another terminal:

```powershell
Set-Location .\frontend
npm ci
npm run dev
```

The Vite development server is normally available at `http://localhost:5173`; the API is at `http://localhost:8080`. Set `VITE_API_BASE_URL` when the API is hosted at a different URL.

## Run with Docker Compose

Copy `.env.example` to `.env`, replace every placeholder with unique values, and run:

```powershell
docker compose up --build
```

The frontend is served at `http://localhost:5173`, the API at `http://localhost:8080`, and MongoDB at `localhost:27017`. The Compose MongoDB instance is intended for local development; configure authentication and network restrictions before exposing a deployment.

## Tests

From `backend/`:

```powershell
mvn test
```

The backend tests include unit tests, an HTTP booking-flow integration test with persistence mocked, and a 100-thread seat-claim concurrency test that verifies only one claimant succeeds. From `frontend/`:

```powershell
npm ci
npm run build
```

## API summary

All API paths are prefixed with `/api`.

| Area | Routes |
|---|---|
| Auth | `POST /auth/register`, `POST /auth/login` |
| Movies | `GET /movies`, `GET /movies/{id}`, `GET /movies/{id}/shows` |
| Seats | `GET /shows/{id}/seats`, `POST /shows/{id}/hold`, `POST /shows/{id}/release` |
| Payments / bookings | `POST /payments/mock`, `GET /bookings/me`, `POST /bookings/{id}/cancel` |
| Admin (ADMIN role) | CRUD `/admin/movies`, `/admin/theatres`, `/admin/shows`; `GET /admin/stats` |

Protected routes require an `Authorization: Bearer <JWT>` header. Public registration always creates a `USER`; admin accounts should be provisioned through a trusted process or the seeded admin credentials.

## Preventing double-booking

Each show seat has a unique MongoDB compound index on `(showId, seatLabel)`. A hold uses a single MongoDB `findAndModify` for each requested seat, with its filter matching only an `AVAILABLE` seat or a `HELD` seat whose `heldUntil` has passed. MongoDB applies this update atomically, so concurrent requests cannot both claim the same available seat. If any seat in a multi-seat hold cannot be claimed, the service releases the seats it claimed earlier in that request and returns a conflict.

Holds last eight minutes. Confirmation rechecks the owner and expiry, then atomically changes each held seat to `BOOKED`; invalid or expired holds fail. A unique payment ID on bookings makes retries idempotent. Cancellation releases the seats, and a scheduled task clears expired holds every 60 seconds. Multi-document transactions are not used; the service compensates by rolling back seats claimed during a partial operation.

The hold-rate limit is per application instance: 10 hold requests per user per minute. For a horizontally scaled deployment, use a shared rate-limit store so the limit applies across instances.

Admins can replace a movie's poster through `PUT /api/admin/movies/{id}/poster` with `{"posterUrl":"https://example.com/poster.jpg"}`. Poster URLs returned by OMDb and manual overrides must be valid HTTP or HTTPS URLs. If a poster cannot be fetched or later fails to load, the frontend shows the movie's gradient fallback.
