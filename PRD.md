# Encore: Product Requirements & Build Plan

> **Encore** is a working name. Change it whenever you want.
> A seat-based ticket booking platform for concerts, comedy shows, theatre and sports. It is built to learn production-grade Java Full Stack development.
>
> **Status:** Plan v1 (2026-11-20). This is a living document. When requirements or resources change, update this file and add a line to the Changelog at the bottom.

---

## 1. Why this project exists

| Goal | How Encore achieves it |
|---|---|
| Learn the Java skills that job posts ask for and Taskboard didn't cover | Flyway, Redis, Testcontainers, JUnit 5 + Mockito, pessimistic/conditional locking, scheduled jobs, SSE, refresh-token auth, CI with GitHub Actions, observability |
| Have a portfolio project with real engineering stories | "How do you stop two people from booking the same seat?" comes up a lot in interviews, and this project answers it with code and tests |
| Stand out visually | 3D venue view, a "view from your seat" camera, themed modes, motion design |
| Stay finishable | Phases have a strict order. Phases 1–4 are the core MVP; every later phase is optional and can be shipped on its own |

> **Hinglish mein:** Taskboard mein humne Spring Boot, JPA, JWT, WebSocket aur Docker seekh liya. Encore ka kaam hai woh cheezein sikhaana jo Taskboard mein *nahi* thi: **tests, Flyway migrations, Redis, concurrency control, payments, background jobs, CI**. Yahi cheezein interviews mein "production experience" ke naam pe poochi jaati hain. 3D aur animations portfolio ko yaad rakhne layak banate hain, lekin asli value backend ki correctness mein hai.

---

## 2. Users & roles

| Role | Can do |
|---|---|
| `CUSTOMER` | Browse events, pick seats, hold, pay, view/download tickets, join waitlist, form squads, resell/transfer tickets |
| `ORGANIZER` | Create venues and seat layouts, create events and shows, set price tiers, open sales, see sales dashboard, scan tickets at entry |
| `ADMIN` | Everything, plus manage users/organizers and cancel any event |

A user has exactly one role, stored as an enum on `users`. That keeps things simpler than Taskboard's per-board roles, and Spring Security's `@PreAuthorize("hasRole('ORGANIZER')")` maps onto it directly.

---

## 3. Core features (what every ticket site has)

1. Register / log in / log out, with a short-lived access token and a rotating refresh token.
2. Browse and search events (by city, category, date, price), with an event detail page.
3. Show page with an interactive seat map (2D first, 3D later).
4. **Seat hold:** selected seats are reserved for you for 10 minutes while you pay.
5. Checkout with a payment step (mock gateway first, real test-mode gateway later).
6. Booking confirmation, QR-code ticket, PDF download, email confirmation.
7. "My Tickets" page.
8. Organizer: venue builder (rows × seats per section), events, shows, price tiers, sales dashboard.
9. Organizer: ticket check-in by scanning a QR code.

---

## 4. Signature features (what other booking sites usually lack)

Each feature has a phase number (§11) and a priority: **Must** = part of the portfolio pitch, **Nice** = add if time allows.

| # | Feature | What it does | What makes it hard (and worth learning) | Phase | Priority |
|---|---|---|---|---|---|
| S1 | **All-in transparent pricing** | The price you see on the seat is the price you pay. Fees are shown as a breakdown up front, never added at the last step | BigDecimal money maths, one pricing service as the only source of truth | 4 | Must |
| S2 | **Best Seats Together finder** | "4 seats, under ₹2,000 each, together, closest to centre" → the system suggests the best block | An algorithm over the seat grid (sliding window per row + scoring) with unit tests | 3 | Must |
| S3 | **Live seat map** | Seats change colour within a second when someone else holds or books them. Also shows "23 people looking at this show" | Server-Sent Events + Redis pub/sub (works across multiple backend instances, unlike Taskboard's in-memory broker) | 5 | Must |
| S4 | **Fair virtual waiting room** | For high-demand drops, users join a queue with a visible position and ETA, and are let in in batches. Refreshing doesn't lose your place | Redis sorted sets, signed queue tokens, rate limiting | 5 | Must |
| S5 | **Smart waitlist auto-offer** | Sold out? Join the waitlist for a zone. When a hold expires or a booking is cancelled, the next person gets an exclusive 10-minute offer by email/notification | Scheduled jobs, domain events, state machine for offers | 5 | Must |
| S6 | **3D venue + "view from your seat"** | A 3D model of the venue. Clicking a seat flies the camera to that seat so you see the stage from there before paying | React Three Fiber, instanced meshes for thousands of seats, camera animation, 2D fallback | 6 | Must |
| S7 | **Accessibility-first seat filters** | Filter by wheelchair space, step-free access, aisle seat, companion seat. Reduced-motion and "Lite" mode respected everywhere | Seat attributes in the data model, accessible UI | 3 / 6 | Must |
| S8 | **Squad booking + split pay** | Hold a block of seats for a group. Invite friends by link; each pays their own share within the hold window. If someone doesn't pay, their seat is released and the rest keep theirs | Partial-success transactions, deadlines, a group state machine | 7 | Nice |
| S9 | **Face-value resale & safe transfer** | Resell a ticket for at most face value (no scalping) or transfer it to a friend. The old QR is invalidated instantly | Ownership transfer, invalidating credentials, audit trail | 8 | Nice |
| S10 | **Rotating anti-screenshot QR** | The ticket QR changes every 30 seconds (TOTP-style), so a screenshot can't be resold. The scanner validates the time window | HMAC, TOTP algorithm, clock-skew tolerance | 8 | Nice |
| S11 | **Add to calendar + show-day reminders** | `.ics` download, plus a reminder email 24h before the show | iCalendar format, scheduled jobs | 4 / 5 | Nice |

> **Hinglish mein:** BookMyShow / Ticketmaster jaise sites pe common shikayatein hain: last step pe hidden fees aana, bots sab tickets le jaana, sold out ke baad koi option na hona, scalpers ka 5x price pe bechna, aur seat kaisi dikhegi ye pata na hona. Humare signature features exactly in problems ko solve karte hain. Isliye interview mein tum bol sakte ho: "Maine existing products ki problems dekhin aur unke solutions engineer kiye." Ye product thinking dikhata hai, sirf coding nahi.

---

## 5. UI / UX vision

### 5.1 Modes (themes)

| Mode | Look |
|---|---|
| **Light** | Clean, airy, lots of white space |
| **Dark** | Default. Deep navy/black, glowing accents |
| **Cinema** | "House lights down" immersive mode. Everything except the stage and seat map dims, and gets a spotlight glow and subtle film grain. Switches on automatically on the seat-selection step if the user enables it |
| **Lite** | Turns off 3D, heavy blur and large animations. For low-end phones and slow networks. Also turns on automatically when `prefers-reduced-motion` is set |

All colours are design tokens (CSS variables), so a mode is just a different set of token values.

### 5.2 Visual effects & components

- **3D hero** on the home page: a slowly rotating stage with light beams (React Three Fiber), with a static image fallback in Lite mode.
- **3D tilt cards** for event posters (they follow the mouse and have a glare highlight).
- **3D seat map** (S6): instanced seat meshes, hover glow, camera fly-to, an orbit/zoom toggle, and a section-level LOD (level of detail) for big venues.
- **2D seat map** (SVG): always available. Used first in Phase 3, and kept as the accessible / Lite fallback.
- **Ticket reveal animation** after payment: the ticket flips in in 3D, with confetti.
- **Hold countdown** ring that changes colour as time runs out.
- **Page transitions** and shared-element transitions (poster → event page) with Motion.
- **Skeleton loaders**, toasts, command palette (Ctrl+K) for search.
- Built on **shadcn/ui** (Radix primitives) so dialogs, menus and forms are accessible by default.

### 5.3 Pages

| Route | Who | Purpose |
|---|---|---|
| `/` | All | Hero, trending events, categories |
| `/events` | All | Search + filters |
| `/events/[slug]` | All | Event detail, list of shows |
| `/shows/[id]/queue` | Customer | Virtual waiting room (S4) |
| `/shows/[id]/seats` | Customer | Seat map (2D/3D), Best Seats finder, filters |
| `/checkout/[holdId]` | Customer | Price breakdown, payment, countdown |
| `/bookings/[ref]` | Customer | Confirmation, ticket reveal |
| `/me/tickets` | Customer | My tickets, QR, PDF, transfer/resell |
| `/me/waitlist` | Customer | Waitlist entries and offers |
| `/squads/[code]` | Customer | Squad page: who paid, who hasn't |
| `/login`, `/register` | All | Auth |
| `/organizer/venues` + `/organizer/venues/[id]/builder` | Organizer | Venue + seat layout builder |
| `/organizer/events` + `/organizer/events/[id]` | Organizer | Events, shows, price tiers |
| `/organizer/shows/[id]/dashboard` | Organizer | Sales stats, live occupancy |
| `/organizer/scan` | Organizer | Camera QR scanner for check-in |
| `/admin` | Admin | Users, organizers, events |

---

## 6. Tech stack

### 6.1 Backend

| Tech | Use | New vs Taskboard? |
|---|---|---|
| Java 21 (Temurin) | Records, sealed interfaces, pattern matching, virtual threads | Deeper use |
| Spring Boot 4.2.x, Maven wrapper | Same as Taskboard, so setup is familiar | Same |
| Spring Web MVC | REST controllers | Same |
| Spring Data JPA + Hibernate | ORM | Same |
| **Flyway** | Versioned SQL migrations (`ddl-auto=validate`) | **New** |
| Spring Security + JWT (jjwt) | Access token (15 min) + **refresh token in httpOnly cookie with rotation** | **Upgraded** |
| **Spring Data Redis** | Waiting room, pub/sub, caching, rate limiting, viewer counts | **New** |
| **Spring Cache** | Cache event listings in Redis | **New** |
| **SseEmitter** (Server-Sent Events) | Live seat map stream | **New** |
| **`@Scheduled` jobs + ShedLock** | Expire holds, waitlist offers, reminders (ShedLock keeps a job from running twice when there are 2 instances) | **New** |
| **Bucket4j** | Rate limiting (hold and login endpoints) | **New** |
| Spring Mail + **Mailpit** (Docker) | Emails captured locally, nothing really sent | **New** |
| **ZXing** + **OpenPDF** | QR code generation, PDF tickets | **New** |
| **Spring Boot Actuator + Micrometer** | Health, metrics, Prometheus endpoint | **New** |
| **JUnit 5, Mockito, AssertJ, Testcontainers** | Unit + integration tests against real Postgres/Redis | **New** |
| Lombok (limited) | Only on entities; DTOs are records | Same |
| springdoc-openapi | Swagger UI for the API | **New** |

### 6.2 Frontend

| Tech | Use |
|---|---|
| Next.js 16 (App Router), React 19, TypeScript 5 | Same base as Taskboard |
| Tailwind CSS 4 + shadcn/ui | Styling + accessible components |
| **TanStack Query** | Server state, caching, refetch on SSE events (you used this in the ERP) |
| React Hook Form + Zod | Forms |
| **React Three Fiber + @react-three/drei** | 3D venue, hero, ticket reveal |
| Motion | Animations, page transitions |
| **next-themes** | Light / Dark / Cinema / Lite modes |
| lucide-react, sonner | Icons, toasts |
| `@yudiel/react-qr-scanner` (or similar) | Organizer check-in scanner |

### 6.3 Infrastructure

| Service (Docker Compose) | Port on host | Notes |
|---|---|---|
| `postgres` 17 | 5434 | 5432 is your local Postgres and 5433 is Taskboard's |
| `redis` 7 | 6379 | |
| `mailpit` | 8025 (web UI), 1025 (SMTP) | View sent emails in the browser |
| `backend` | 8081 | 8080 is left free for Taskboard |
| `frontend` | 3001 | 3000 is left free for Taskboard |
| `prometheus` + `grafana` | 9090 / 3002 | **Optional profile** (`--profile monitoring`), because of the 7.8 GB RAM limit |

CI: **GitHub Actions** builds the backend, runs the tests (Testcontainers works on GitHub runners), and lints/builds the frontend on every push.

> **Hinglish mein: Kyun ye stack?**
> - **Flyway kyun, `ddl-auto=update` kyun nahi?** Taskboard mein Hibernate khud tables bana raha tha. Production mein ye risky hai: column rename/delete nahi hota, aur kisi ko pata nahi ki DB kis "version" pe hai. Flyway mein har change ek numbered SQL file hai (`V1__init.sql`, `V2__add_waitlist.sql`). Ye Prisma migrations jaisa hi hai jo tumne ERP mein use kiya. Hibernate ko `validate` mode pe rakhenge: woh sirf check karega ki entity aur table match karte hain.
> - **Redis kyun?** Waiting room, "kitne log dekh rahe hain", rate limiting: ye sab cheezein bahut fast honi chahiye aur temporary hain. Inke liye Postgres overkill hai. Redis in-memory hai, isliye microseconds mein kaam karta hai. Lekin **seat ki ownership ka final truth Postgres mein hi rahega** (details §8 mein).
> - **SSE kyun, WebSocket kyun nahi?** Live seat map mein data sirf server → client jaata hai. SSE plain HTTP hai, browser khud reconnect karta hai, aur code simple hai. Taskboard mein tumne WebSocket/STOMP seekh liya, toh yahan SSE seekhna ek naya tool add karta hai. Redis pub/sub ke saath ye multiple backend instances pe bhi kaam karega. Taskboard ka in-memory broker ye nahi kar sakta tha.
> - **Refresh token cookie mein kyun?** Taskboard mein JWT `localStorage` mein tha. Agar site pe XSS ho jaye toh attacker token chura sakta hai. Ab access token sirf memory mein rahega (15 min), aur refresh token `httpOnly` cookie mein, jise JavaScript padh hi nahi sakti. Har refresh pe naya token milega (rotation), aur purana token dobara use hua toh poori family revoke ho jayegi (reuse detection).
> - **Testcontainers kyun, H2 kyun nahi?** H2 ek fake in-memory DB hai. `SELECT ... FOR UPDATE SKIP LOCKED` jaisi Postgres features usmein alag behave karti hain. Testcontainers tests ke time asli Postgres aur Redis Docker mein chala deta hai, toh jo test pass hua woh production mein bhi sach hai.

---

## 7. Architecture

### 7.1 Shape: a modular monolith

```
Browser (Next.js, :3001)
   │  REST  /api/*  ──► Next.js rewrite ──► Spring Boot (:8081)
   │  SSE   /api/shows/{id}/stream ──────────► (direct to backend, see risk R3)
   │
Spring Boot
   ├── auth        login, register, refresh, logout
   ├── user
   ├── venue       venues, sections, seats, layout generator
   ├── catalog     events, shows, price tiers, search
   ├── inventory   show_seats, holds, best-seats finder        ◄── the heart
   ├── booking     bookings, pricing, checkout
   ├── payment     PaymentGateway interface + MockGateway (+ Stripe/Razorpay later)
   ├── ticket      QR, PDF, check-in, transfer, resale
   ├── queue       waiting room (Redis)
   ├── waitlist    entries + offers
   ├── squad       group booking
   ├── realtime    SSE emitters + Redis pub/sub bridge
   ├── notification email (Mailpit), reminders
   └── common      errors (RFC 9457), security, config, base entities
        │
        ├── PostgreSQL 17  (source of truth)
        └── Redis 7        (speed + coordination, never the only copy of important data)
```

> **Hinglish mein: Microservices kyun nahi?** Microservices se distributed transactions, network failures aur bahut saari deployment complexity aati hai. Woh hum agle project (e-commerce) mein seekhenge, jahan unki zarurat hai. Abhi ek **modular monolith** banayenge: ek hi app, lekin har feature apne package mein, clear boundaries ke saath (package-by-feature, jaise Taskboard mein). Agar baad mein `payment` ko alag service banana ho toh boundary already bani hui hai. Industry mein bhi bahut companies yahi approach use karti hain: pehle monolith, zarurat pade toh baad mein split.

### 7.2 Rules (carried over from Taskboard, plus new ones)

1. Controller → Service → Repository. Controllers never touch repositories.
2. DTOs are Java `record`s. Entities never leave the service layer.
3. All errors are RFC 9457 `ProblemDetail`, handled in one `@RestControllerAdvice`.
4. **Money is `BigDecimal`** (DB: `NUMERIC(12,2)`), never `double`.
5. **Time is `Instant`** in UTC in the DB (`TIMESTAMPTZ`). Convert to the venue's zone only for display.
6. Side effects (email, SSE broadcast) happen in `@TransactionalEventListener(AFTER_COMMIT)`, so a rolled-back change is never announced (same as Taskboard).
7. Every schema change is a new Flyway file. Never edit an applied migration.
8. Every feature phase ships with tests (§12).

---

## 8. The core problem: seat holds & double-booking

This is the most important design decision in the project and the one most likely to come up in interviews.

**Requirement:** two users clicking the same seat at the same millisecond must never both get it. A hold must be all-or-nothing: if you want 4 seats and 1 is taken, you get none, not 3.

### 8.1 Options considered

| Approach | How | Problem |
|---|---|---|
| A. Check then update in Java | `if (seat.status == AVAILABLE) seat.status = HELD` | **Race condition.** Both requests read AVAILABLE before either writes. Double booking |
| B. Optimistic locking (`@Version`) | What Taskboard used for cards | Safe, but under heavy contention (a hot show) most requests fail and retry, which wastes work. Fine when conflicts are rare (Taskboard), bad when they are common (ticket drops) |
| C. Pessimistic lock (`SELECT ... FOR UPDATE`) | Lock the rows, check, update | Safe, but it takes two round trips and holds the lock longer. Deadlock risk if two users lock seats in a different order (fixed by always sorting seat ids) |
| D. Redis-only lock (`SET NX`) | Seat key in Redis | Very fast, but if Redis restarts or fails over, holds are lost and the DB can disagree. Needs a second source of truth anyway |
| **E. Atomic conditional UPDATE** ✅ | One SQL statement updates the seats **only if** they are still free, then checks the row count | **Chosen.** Shown below |

```sql
UPDATE show_seats
SET    status = 'HELD', hold_id = :holdId, held_until = now() + interval '10 minutes', version = version + 1
WHERE  show_id = :showId
  AND  seat_id IN (:seatIds)
  AND  (status = 'AVAILABLE' OR (status = 'HELD' AND held_until < now()));
-- Java: if (updatedRows != seatIds.size()) throw SeatsUnavailableException → transaction rolls back → nobody's seats change
```

**Why E wins:**
- Postgres row locks make the statement atomic. A second concurrent statement waits, then re-checks the `WHERE` clause and finds the seats already HELD.
- One round trip, all-or-nothing through the surrounding `@Transactional`.
- Expired holds are treated as free **at the moment of the query**, so correctness doesn't depend on the cleanup job being on time. The job only tidies up.
- Postgres stays the single source of truth. Redis is only used for things that can be rebuilt (queue, viewer counts, caches, pub/sub).

**Proof:** an integration test fires 100 concurrent hold requests for the same seat (using `ExecutorService` + `CountDownLatch`, on real Postgres via Testcontainers) and asserts exactly 1 succeeds. This test goes in the README.

> **Hinglish mein:** Socho 2 log ek hi seat pe ek saath click karte hain. Agar hum Java mein pehle "check" karein aur phir "update", toh dono ka check pass ho sakta hai, kyunki dono ne same time pe padha ki seat free hai. Isko **race condition** kehte hain. Solution: check aur update **ek hi SQL statement** mein karo. Postgres guarantee deta hai ki ek row ko ek time pe ek hi transaction update karega; doosra wait karega aur phir dekhega ki seat ab free nahi rahi. Toh doosre ko 0 rows updated milenge aur hum usko error de denge. Ye simple bhi hai aur bulletproof bhi.

### 8.2 Hold & booking lifecycle

```
show_seat:  AVAILABLE ──hold──► HELD ──pay ok──► BOOKED
                ▲                 │
                └──expire/release─┘     (BLOCKED = organizer took it off sale)

booking:    PENDING_PAYMENT ──► CONFIRMED ──► CANCELLED (refund, phase 8)
                  │
                  ├──► PAYMENT_FAILED  (seats stay HELD until held_until, so the user can retry)
                  └──► EXPIRED         (hold ran out)
```

- Max seats per hold: 10 (configurable). Max active holds per user per show: 1.
- Payment confirmation is **idempotent**: `bookings.idempotency_key` is unique, and payment webhook events are stored with a unique `provider_event_id`, so a duplicate webhook does nothing.
- If payment succeeds *after* the hold expired and the seat was taken by someone else, the booking is marked `PAYMENT_CONFLICT` and refunded automatically. This rare case is documented and tested.

---

## 9. Data model (first draft)

All PKs are UUID. All timestamps are `TIMESTAMPTZ`. Money is `NUMERIC(12,2)`.

| Table | Key columns | Phase |
|---|---|---|
| `users` | id, email (unique), password_hash, name, role, created_at | 1 |
| `refresh_tokens` | id, user_id, token_hash, family_id, expires_at, revoked_at, replaced_by | 1 |
| `venues` | id, organizer_id, name, city, address, timezone, layout_type (`THEATRE`/`STADIUM`/`ARENA`) | 2 |
| `venue_sections` | id, venue_id, name, sort_order, shape params (for 3D: angle, distance, elevation) | 2 |
| `seats` | id, section_id, row_label, number, x, y, z, is_aisle, is_wheelchair, is_companion, is_step_free; unique(section_id, row_label, number) | 2 |
| `events` | id, organizer_id, slug (unique), title, description, category, poster_url, status (`DRAFT`/`PUBLISHED`/`CANCELLED`) | 2 |
| `shows` | id, event_id, venue_id, starts_at, sales_open_at, status, queue_enabled, max_seats_per_order | 2 |
| `price_tiers` | id, show_id, name, price, colour | 2 |
| `show_seats` | id, show_id, seat_id, price_tier_id, status, hold_id, held_until, version; **unique(show_id, seat_id)**; index(show_id, status) | 3 |
| `seat_holds` | id, user_id, show_id, expires_at, status (`ACTIVE`/`CONVERTED`/`EXPIRED`/`RELEASED`) | 3 |
| `bookings` | id, reference (human-readable, e.g. `ENC-7K3P9Q`), user_id, show_id, hold_id, status, subtotal, fees, total, idempotency_key (unique), created_at | 4 |
| `booking_items` | id, booking_id, show_seat_id, price | 4 |
| `payments` | id, booking_id, provider, provider_ref, status, amount | 4 |
| `payment_events` | id, provider_event_id (unique), payload, received_at | 4 |
| `tickets` | id, booking_item_id, holder_user_id, qr_secret, status (`VALID`/`USED`/`TRANSFERRED`/`VOID`), checked_in_at | 4 |
| `waitlist_entries` | id, user_id, show_id, price_tier_id (nullable), qty, status, offer_expires_at | 5 |
| `squads` / `squad_members` | squad: id, show_id, leader_id, hold_id, invite_code, deadline. member: squad_id, user_id, show_seat_id, paid_at | 7 |
| `resale_listings` / `ticket_transfers` | ticket_id, seller/from, buyer/to, price (≤ face value), status | 8 |
| `shedlock` | Required by ShedLock | 3 |

**Seat layout generator:** organizers don't place 2,000 seats by hand. They define sections as "rows A–T, 30 seats each, curved, elevation step 0.4". A service generates the `seats` rows **and** their x/y/z coordinates, which the 2D and 3D maps both use.

> **Hinglish mein: `seats` aur `show_seats` alag kyun?** Ek venue ki physical seat (Row F, Seat 12) hamesha same rehti hai. Lekin us seat ka *status* har show ke liye alag hai: Friday ke show mein booked, Saturday ke show mein free. Isliye `seats` = physical layout (ek baar banti hai), aur `show_seats` = "is show ke liye is seat ka status aur price". Jab organizer naya show banata hai, hum venue ki saari seats `show_seats` mein copy kar dete hain (ek bulk insert). Ye wahi pattern hai jo ERP mein `InventoryItem` (catalog) vs `InventoryUnit` (physical stock) ka tha: template vs instance.

---

## 10. REST API (first draft)

```
# Auth (phase 1)
POST   /api/auth/register
POST   /api/auth/login                    → access token in body, refresh token in httpOnly cookie
POST   /api/auth/refresh                  → rotates the refresh cookie
POST   /api/auth/logout
GET    /api/users/me

# Catalog (phase 2), public GETs
GET    /api/events?city=&category=&from=&to=&q=&page=
GET    /api/events/{slug}
GET    /api/events/{slug}/shows
POST   /api/organizer/venues                         ORGANIZER
POST   /api/organizer/venues/{id}/sections           ORGANIZER  (layout generator)
GET    /api/venues/{id}/layout                       public (seat coordinates for 2D/3D)
POST   /api/organizer/events  | PATCH /api/organizer/events/{id}
POST   /api/organizer/events/{id}/shows
POST   /api/organizer/shows/{id}/price-tiers
POST   /api/organizer/shows/{id}/publish             creates show_seats

# Inventory (phase 3)
GET    /api/shows/{id}/seats                         status of every seat
POST   /api/shows/{id}/best-seats                    { qty, maxPrice, accessibility[] } → suggestions
POST   /api/shows/{id}/holds                         { seatIds[] } → hold (rate limited)
DELETE /api/holds/{holdId}

# Booking & payment (phase 4)
POST   /api/holds/{holdId}/checkout                  header Idempotency-Key → booking + payment intent
POST   /api/payments/mock/{paymentId}/complete       { outcome: SUCCESS | FAIL }  (dev only)
POST   /api/payments/webhook/{provider}              (real gateway, later)
GET    /api/bookings/{reference}
GET    /api/me/tickets
GET    /api/tickets/{id}/pdf
GET    /api/tickets/{id}/calendar.ics
POST   /api/organizer/check-in                       { qrPayload }

# Real-time & fairness (phase 5)
GET    /api/shows/{id}/stream                        SSE: SEAT_HELD, SEAT_RELEASED, SEAT_BOOKED, VIEWERS
POST   /api/shows/{id}/queue/join                    → queue token
GET    /api/shows/{id}/queue/status                  → position, eta, admitted?
POST   /api/shows/{id}/waitlist  | GET /api/me/waitlist
POST   /api/waitlist/{id}/accept                     → converts offer to a hold

# Squads (phase 7) / Resale & transfer (phase 8)
POST   /api/shows/{id}/squads | GET /api/squads/{code} | POST /api/squads/{code}/join | POST /api/squads/{code}/pay
POST   /api/tickets/{id}/transfer | POST /api/tickets/{id}/resale | GET /api/shows/{id}/resale
GET    /api/tickets/{id}/qr                          rotating QR payload (phase 8)
```

The final list will change as we build. Swagger UI at `/swagger-ui.html` is the live reference.

---

## 11. Build phases

Each phase ends with something working that you can demo, tests, and a git commit. **Phases 0–4 = MVP.** After Phase 4 the project is already portfolio-worthy, and every later phase adds one more story.

| Phase | Name | Backend | Frontend | Java / Spring concepts you learn |
|---|---|---|---|---|
| **0** | Foundation | Project via Spring Initializr, Docker Compose (Postgres, Redis, Mailpit), `.env`, Flyway `V1`, health check, ProblemDetail handler, GitHub Actions CI | Next.js app, Tailwind, shadcn/ui, theme tokens + mode switcher, layout shell | Maven profiles, `application.yml`, `@ConfigurationProperties`, Flyway, CI basics |
| **1** | Auth | Users, BCrypt, JWT access token, refresh-token rotation + reuse detection, roles, `@PreAuthorize`, rate-limited login | Login/register with RHF + Zod, auth context, silent refresh, protected routes | Spring Security filter chain (deeper), cookies, `SecureRandom`, hashing, method security, **first Testcontainers tests** |
| **2** | Catalog & venues | Venue + section CRUD, **seat layout generator**, events, shows, price tiers, publish show → bulk-create `show_seats`, search with pagination, Redis cache | Home, event list with filters, event detail, organizer forms, simple 2D layout preview | Streams, `Pageable`, JPA Specifications (dynamic filters), `@Cacheable`, batch inserts, slugs |
| **3** | Seats & holds ⭐ | Seat-status API, **atomic hold (§8)**, release, expiry job (`@Scheduled` + ShedLock), **Best Seats finder (S2)**, accessibility filters (S7), Bucket4j | Interactive **2D SVG seat map**, selection, filters, Best Seats panel, hold countdown | `@Modifying` queries, transactions & isolation, `ExecutorService`/`CountDownLatch` concurrency test, algorithms + unit tests, scheduling |
| **4** | Checkout & tickets | Pricing service (S1), checkout with Idempotency-Key, `PaymentGateway` interface + `MockPaymentGateway`, tickets, QR (ZXing), PDF (OpenPDF), email via Mailpit, `.ics`, check-in | Checkout page with price breakdown, mock pay screen, **ticket reveal animation**, My Tickets, organizer QR scanner | Interfaces & polymorphism (strategy pattern), `BigDecimal`, state machines with enums, `@Async`, `@TransactionalEventListener`, idempotency |
| ✅ | **MVP done** | README with architecture diagram + concurrency-test explanation, push to GitHub | | |
| **5** | Real-time & fairness | SSE + Redis pub/sub live seat map (S3), viewer counter, **virtual waiting room** (S4), **waitlist auto-offer** (S5), 24h reminders | Live seat updates with animation, viewers badge, queue page with position/ETA, waitlist UI | `SseEmitter`, Redis data structures (sorted set, pub/sub, TTL keys), **virtual threads**, domain events |
| **6** | 3D & polish | Venue layout endpoint tuned for 3D (coordinates, sections) | **R3F 3D venue**, "view from your seat" (S6), 3D hero, tilt cards, Cinema + Lite modes, page transitions, perf budget | Mostly frontend. Backend: DTO projections for big payloads, gzip |
| **7** | Squads (S8) | Squad holds, invites, per-member payment, partial release on deadline | Squad page, invite link, payment progress | Complex transactions, partial failure, scheduled deadlines |
| **8** | Resale, transfer, rotating QR (S9, S10) | Face-value resale, transfer, ticket invalidation, TOTP-style QR, real test-mode gateway (Stripe/Razorpay) behind the same interface | Resale marketplace, transfer flow, live rotating QR | HMAC, `javax.crypto`, webhooks + signature verification, adapter pattern |
| **9** | Ops & launch | Actuator + Prometheus + Grafana dashboard (optional profile), structured logs, deploy (e.g. a small cloud VM with Docker Compose) | Lighthouse pass, SEO metadata, OG images | Observability, production config, deployment |

> **Hinglish mein: 3D Phase 6 mein kyun, pehle kyun nahi?** 3D sabse attractive hai, lekin agar seat hold aur payment hi sahi kaam nahi karte toh 3D bekaar hai. Isliye pehle 2D seat map ke saath poora booking flow solid banayenge (Phases 3–4). Phir 3D sirf ek naya "view" hoga jo same data (seat coordinates) aur same APIs use karega. Backend ko kuch change nahi karna padega. Ise **separation of concerns** kehte hain: data ek, views do.

---

## 12. Quality bar (definition of done for every phase)

- [ ] Feature works end to end in the browser.
- [ ] **Unit tests** for pure logic (pricing, best-seats algorithm, state transitions) with JUnit 5 + AssertJ, using Mockito where a dependency must be faked.
- [ ] **Integration tests** for every new endpoint (`@SpringBootTest` + MockMvc + Testcontainers): happy path, validation error, 401/403/404, and conflict cases.
- [ ] Flyway migration added, never edited after being applied.
- [ ] CI is green.
- [ ] No secrets in code. `.env.example` updated.
- [ ] CLAUDE.md "Status" section updated.

**Target:** meaningful tests on the risky parts (holds, payments, auth), not a coverage percentage.

---

## 13. Non-functional requirements

| Area | Requirement |
|---|---|
| Correctness | Zero double bookings, proven by a concurrency test |
| Security | BCrypt, short access tokens, httpOnly refresh cookie with rotation, role checks in the service layer, rate limits on login and holds, 404 for resources you can't see (same principle as Taskboard), webhook signature verification, no PII in logs |
| Performance (local) | Seat-status endpoint for a 2,000-seat venue returns a compact payload (arrays, not nested objects). The 3D view stays smooth using instanced meshes |
| Accessibility | The full booking flow works with keyboard and screen reader through the 2D map. Reduced motion respected. Colour isn't the only signal for seat status (icons/patterns too) |
| Responsiveness | Works at phone width. 3D defaults to Lite on small screens |
| Resource limits | Dev stack fits in 7.8 GB RAM: Postgres + Redis + Mailpit + backend + `next dev`. Monitoring is opt-in |

---

## 14. Risks & open decisions

| # | Risk / decision | Plan |
|---|---|---|
| R1 | **RAM (7.8 GB)** with Docker + IntelliJ/VS Code + Next.js + 3D | Run the backend from the IDE, not in Docker, during dev. Monitoring profile off by default. Limit the JVM with `-Xmx512m` in Docker |
| R2 | **Real payment gateway account** (Stripe India onboarding can be restrictive) | Mock gateway first behind an interface. Choose Stripe or Razorpay test mode in Phase 8, or stay on mock: the architecture story is the same |
| R3 | **SSE through the Next.js rewrite proxy** may buffer the stream | Spike it in Phase 5. Fallback: the browser connects to the backend directly with a CORS rule for the frontend origin only |
| R4 | **3D performance** on low-end devices | Instancing, LOD, Lite mode, 2D fallback always available |
| R5 | **Scope creep** (11 signature features) | Phases 7–8 are explicitly optional. The MVP is Phases 0–4 |
| R6 | **Event posters / images** | Start with URL fields + local `/public` images. Add MinIO in a later phase only if needed |
| D1 | Project name | "Encore" for now |
| D2 | Deployment target | Decide in Phase 9 (a cloud VM with Docker Compose is the simplest real deployment) |

---

## 15. Out of scope (for now)

Microservices, Kafka, Kubernetes (saved for the next project); seat-level dynamic pricing; native mobile apps; multiple currencies; refunds through a real gateway (mock refunds only until Phase 8); social login; admin analytics beyond the organizer dashboard; i18n.

---

## 16. How we'll work (learning workflow)

- You type all the code yourself. For every step you get:
  1. **What and why:** the concept in Hinglish, alternatives, and why we chose this one.
  2. **Files to create**, with the exact path.
  3. **Full file contents** with line-by-line comments explaining the Java/Spring concepts.
  4. **How to run and check it** (command, expected output, a curl/HTTP request, or a test).
- After you say "done", I read and run your code to verify it, because typos that compile (wrong annotation, mismatched path variable) are the common bug.
- One small step at a time. Bigger phases are split into sub-steps (3.1, 3.2, …).
- Frontend: same method, but explanations focus on the new parts (R3F, SSE, TanStack Query patterns), since you already know React/Next.js.

---

## Changelog

| Date | Change |
|---|---|
| 2026-11-20 | Plan v1 created |
| 2026-11-21 | Spring Boot 4.1.x → 4.2.x (4.2.0 is the current stable release on Spring Initializr) |
