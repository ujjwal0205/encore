# Encore: Product Requirements & Build Plan

> **Encore** is a working name. Change it whenever you want.
> A seat-based ticket booking platform for concerts, comedy shows, theatre and sports. It is built to learn production-grade Java Full Stack development.
>
> **Status:** Plan v1 (2026-11-20), 3D stadium design added 2026-12-02 (§17). This is a living document. When requirements or resources change, update this file and add a line to the Changelog at the bottom.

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
| S6 | **3D stadium + "view from your seat"** | A realistic 3D open-air football stadium in real metres. Clicking a seat flies the camera to that seat so you see the pitch from there before paying. Design: §17 | Three.js via React Three Fiber, instanced meshes + LOD for 40k–80k seats, section-based loading, camera animation, 2D fallback | 6 | Must |
| S7 | **Accessibility-first seat filters** | Filter by wheelchair space, step-free access, aisle seat, companion seat. Reduced-motion and "Lite" mode respected everywhere | Seat attributes in the data model, accessible UI | 3 / 6 | Must |
| S8 | **Squad booking + split pay** | Hold a block of seats for a group. Invite friends by link; each pays their own share within the hold window. If someone doesn't pay, their seat is released and the rest keep theirs | Partial-success transactions, deadlines, a group state machine | 7 | Nice |
| S9 | **Face-value resale & safe transfer** | Resell a ticket for at most face value (no scalping) or transfer it to a friend. The old QR is invalidated instantly | Ownership transfer, invalidating credentials, audit trail | 8 | Nice |
| S10 | **Rotating anti-screenshot QR** | The ticket QR changes every 30 seconds (TOTP-style), so a screenshot can't be resold. The scanner validates the time window | HMAC, TOTP algorithm, clock-skew tolerance | 8 | Nice |
| S11 | **Add to calendar + show-day reminders** | `.ics` download, plus a reminder email 24h before the show | iCalendar format, scheduled jobs | 4 / 5 | Nice |

> **Hinglish mein:** BookMyShow / Ticketmaster jaise sites pe common shikayatein hain: last step pe hidden fees aana, bots sab tickets le jaana, sold out ke baad koi option na hona, scalpers ka 5x price pe bechna, aur seat kaisi dikhegi ye pata na hona. Humare signature features exactly in problems ko solve karte hain. Isliye interview mein tum bol sakte ho: "Maine existing products ki problems dekhin aur unke solutions engineer kiye." Ye product thinking dikhata hai, sirf coding nahi.

---

## 5. UI / UX vision

### 5.1 Modes (themes + effects)

Two **independent** settings, so a user can combine them (for example Dark + Lite on an old phone):

**Theme** (colours), stored by `next-themes` as a class on `<html>`:

| Theme | Look |
|---|---|
| **Light** | Clean, airy, lots of white space |
| **Dark** | Default. Deep navy/black, glowing accents |
| **Cinema** | "House lights down" immersive mode. Very dark warm background with a spotlight-gold accent. Later (Phase 6): everything except the stage and seat map dims, with a spotlight glow and subtle film grain, and it can switch on automatically on the seat-selection step if the user enables it |

**Effects** (performance), stored in `localStorage` as `data-effects` on `<html>`:

| Effects | Behaviour |
|---|---|
| **Full** | Default. 3D, animations, blur |
| **Lite** | Turns off 3D, heavy blur and large animations. For low-end phones and slow networks. Turns on automatically when `prefers-reduced-motion` is set, unless the user picked Full |

All colours are design tokens (CSS variables), so a theme is just a different set of token values. Seat-status colours (`--seat-available`, `--seat-held`, `--seat-booked`, `--seat-selected`) are tokens too, shared by the 2D map and the 3D stadium.

> **Hinglish mein: do settings kyun?** Lite rang ka sawaal nahi, speed ka sawaal hai. Agar Lite ek "theme" hota toh Lite chunte hi rang bhi badal jaate. Purane phone wala user dark + lite chahega, isliye dono alag switches hain.

### 5.2 Visual effects & components

- **3D hero** on the home page: a slowly rotating stage with light beams (React Three Fiber), with a static image fallback in Lite mode.
- **3D tilt cards** for event posters (they follow the mouse and have a glare highlight).
- **3D stadium seat map** (S6): instanced seat meshes, hover glow, camera fly-to, an orbit/zoom toggle, and a section-level LOD (level of detail). Full design in §17.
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
| Spring Security + **OAuth2 Resource Server** (JWT, HS256 via Nimbus) | Access token (15 min) verified by Spring's built-in bearer-token support, no custom JWT filter. **Refresh token in httpOnly cookie with rotation** | **Upgraded** |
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
| **Three.js via React Three Fiber + @react-three/drei + @react-three/postprocessing** | 3D stadium, hero, ticket reveal. Models from Blender (`.glb`). See §17 |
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
| `seats` | id, section_id, row_label, number, x, y, z (metres, `NUMERIC(8,3)`, world rules in §17.3), facing_deg, is_aisle, is_wheelchair, is_companion, is_step_free; unique(section_id, row_label, number) | 2 |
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

**Seat layout generator:** organizers don't place thousands of seats by hand. They define sections as "rows A–T, 30 seats each, curved, row depth 0.8 m, riser 0.4 m". A service generates the `seats` rows **and** their coordinates in metres plus `facing_deg`, which the 2D and 3D maps both use. For stadiums it works per stand and tier (§17.4).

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
GET    /api/venues/{id}/layout                       public (stands, tiers, sections; no seats)
GET    /api/venues/{id}/sections/{sectionId}/seats   public (seat coordinates as compact arrays, §17.6)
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
| **6** | 3D & polish | Section-based layout/status endpoints tuned for 3D (§17.6) | **Spike first** (answers §17.8, measures §17.7), then the **3D stadium** (S6), "view from your seat", 3D hero, tilt cards, Cinema + Lite modes, page transitions | Mostly frontend. Backend: DTO projections for big payloads, gzip |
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
| Performance (local) | Seat data loads per section as compact arrays (not nested objects), so an 80,000-seat stadium never loads all seats at once. The 3D view meets the budgets in §17.7 using instanced meshes and LOD |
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
| R4 | **3D performance** on low-end devices, now with a 40k–80k seat stadium | Instancing, LOD, section-based loading, Lite mode, 2D fallback always available. Budgets and spike in §17.7 |
| R7 | **3D design keeps changing** | All 3D details live in §17 with Locked/Decided/Draft/Open labels and a decision log. Only the 🔒 world rules (§17.3) are expensive to change |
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

## 17. 3D stadium design (living section)

> This is the single home for the 3D venue design. Other sections link here instead of repeating details. The idea is still open and **will change often**, so every item carries a status:
>
> | Status | Meaning | How to change it |
> |---|---|---|
> | 🔒 **Locked** | Other things depend on it (database, API, saved data) | Only with a decision-log entry (§17.9) **and** a migration plan |
> | ✅ **Decided** | Chosen, but nothing is built on it yet | Edit freely; add a decision-log entry |
> | 🧪 **Draft** | A starting guess; a spike or measurement will confirm it | Edit freely |
> | ❓ **Open** | Not decided yet; listed in §17.8 | Move it to Draft/Decided when answered |
>
> **Rule:** when a 3D decision changes, update this section and add one line to §17.9. The main Changelog only gets a line when the change affects the plan outside §17.

> **Hinglish mein: ye section alag kyun?** Stadium ka idea abhi khula hai aur baar baar badlega. Agar details poore PRD mein bikhri rahein toh har badlav pe 6 jagah edit karna padega aur kahin na kahin purani baat reh jaayegi. Isliye 3D ka sab kuch yahan ek jagah, aur har cheez pe label: 🔒 wali cheezein (jaise "1 unit = 1 meter") database mein save hoti hain, unhe badalna mehnga hai. Baaki (effects, colours, budgets) jab chaho badlo.

### 17.1 Vision (✅ Decided)

The flagship venue is a **large open-air football stadium**, modelled in **real metres**, that looks realistic: floodlights, sky, pitch, stands and crowd. A customer can orbit the stadium, pick a section, see seat availability live, and use **"view from your seat"** to see the pitch from that exact seat before paying. The 3D view sits on top of the same booking flow as the 2D map; it never replaces it.

Other venue types (theatre, arena) keep working through the same data model; the stadium is the showcase.

### 17.2 Tech stack for 3D (✅ Decided)

| Layer | Choice | Why |
|---|---|---|
| App framework | **Next.js** (unchanged) | Booking, auth, checkout, tickets and SEO are 2D app work. 3D is one part of one page |
| 3D engine | **Three.js**, used through **React Three Fiber (R3F)** | R3F *is* Three.js with React components. Raw Three.js objects, custom shaders and materials all still work. The render loop (`useFrame`) runs outside React renders, so there is no speed cost |
| Helpers | `@react-three/drei` (camera controls, loaders, `Instances`, `Detailed` LOD, environment) | Saves writing common pieces by hand |
| Effects | `@react-three/postprocessing` (bloom, vignette, tone mapping) + custom GLSL shaders | Floodlight glow and cinematic look |
| Modelling | **Blender** → `.glb` (glTF) | Open standard, free tool, Three.js loads it directly |
| Compression | Draco or Meshopt (geometry), KTX2 (textures) | Smaller downloads |
| Future | Three.js `WebGPURenderer` + TSL shaders | 🧪 Draft: evaluate in Phase 6; WebGL stays the default for wide device support |

Rejected: plain Three.js without React (the whole booking UI would be hand-built and hard to keep in sync with the cart), Babylon.js (weaker React integration), Unity WebGL (very heavy downloads, poor on phones), Spline (no-code, not enough control for 60k data-driven seats).

> **Hinglish mein:** Next.js poora mall hai (billing, entry, dukaanein), Three.js uski IMAX screen hai. Dono saath chalte hain, ek doosre ki jagah nahi. R3F se Three.js React ke andar chalta hai, aur ek hi React state (selected seats, hold timer) 2D UI aur 3D dono mein dikhti hai.

### 17.3 World rules (🔒 Locked once Phase 2 ships)

These rules are stored in the database through seat coordinates, so they are hard to change later.

| Rule | Value |
|---|---|
| Unit | **1 unit = 1 metre** (Three.js and the database use the same numbers) |
| Origin `(0, 0, 0)` | **Centre spot of the pitch**, at pitch-surface height |
| Axes | **y = up** (Three.js default). **x = along the halfway line** (touchline to touchline), **z = along the length of the pitch** (goal to goal) |
| Seat position | `x, y, z` = the **centre of the seat cushion**, in metres |
| Seat facing | `facing_deg` = the horizontal direction the seat faces, in degrees (0° = facing −z, increasing clockwise when viewed from above) |
| Eye position | Seat position + `(0, 1.15, 0)` (🧪 Draft: a typical seated eye height). Used for "view from your seat" |
| Precision | Stored with millimetre precision (`NUMERIC(8,3)`) |
| 2D map | Top-down projection of the same data: SVG `x` = world `x`, SVG `y` = world `z` |

> **Hinglish mein: ye cheezein locked kyun?** Seat ka `x, y, z` database mein save hota hai. Agar baad mein "1 unit = 1 foot" ya origin ko corner pe le jaayein, toh har stadium ki har seat ka data badalna padega (migration). Isliye ye rules Phase 2 se pehle pakke karne hain. Effects, colours, model ki detail jaisi cheezein kabhi bhi badal sakti hain.

### 17.4 Stadium shape and scale (🧪 Draft)

| Item | Starting value | Note |
|---|---|---|
| Pitch | 105 m × 68 m | Common international size |
| Capacity | Design for **up to 80,000** seats; demo stadium **~40,000** | The demo size can grow once performance is measured |
| Layout | 4 stands (North, South, East, West), each with 2 tiers (lower, upper); corners optional | Sections are generated per stand and tier |
| Row depth | ~0.8 m | Distance between rows |
| Riser height | ~0.35 m lower tier, ~0.5 m upper tier | Steeper upper tier keeps the view clear |
| Seat width | ~0.5 m | |
| Section size | ~500–1,500 seats | Unit of loading, LOD and live updates |

The **seat layout generator** (§9) takes stand/tier parameters (start distance from the pitch, rows, seats per row, row depth, riser height, curve) and produces seats with world coordinates and `facing_deg`. Organizers never place seats by hand.

### 17.5 Rendering approach (✅ Decided unless marked)

| Problem | Approach |
|---|---|
| Tens of thousands of seats | **InstancedMesh**: one draw call per seat-state material, not one object per seat |
| Seat colour by status | Per-instance colour attribute, updated in place when SSE events arrive (no re-render of the scene) |
| Far vs near detail | **LOD**: far away, each section is one simple block coloured by availability %; close up, individual seats |
| Picking a seat | Raycast against the instanced mesh of the open section only |
| Static structure (stands, roof, pitch) | Modelled in Blender, loaded once as `.glb`; never per-seat |
| Lighting | **Baked lighting** for static parts (Blender) + HDRI environment + a few real-time lights for floodlight effects |
| Crowd | 🧪 Draft: instanced low-poly or billboard figures on booked seats only, off in Lite mode |
| Camera | Orbit view of the whole stadium; fly-to animation into a section; "view from your seat" places the camera at the eye position looking toward the pitch centre |
| Fallback | The 2D SVG map is always available and is the accessible path (§13). Lite mode turns 3D off |

> **Hinglish mein: InstancedMesh kyun?** 40,000 seats ke liye 40,000 alag objects banaye toh GPU ko 40,000 baar "draw" bolna padega, aur browser atak jaayega. InstancedMesh mein ek hi seat ka shape ek baar GPU ko diya jaata hai, saath mein 40,000 positions aur colours ki list. Ek command, saari seats. Seat book hui toh bas list mein uska colour badla.

### 17.6 Data contract with the backend (🧪 Draft, finalised in Phase 2/3)

The 3D view uses **the same data and APIs** as the 2D map. Loading is split so the browser never downloads 80,000 seats at once:

| Request | Returns | When |
|---|---|---|
| `GET /api/venues/{id}/layout` | Stands, tiers, sections (outline, centre, seat count). No individual seats | Page load |
| `GET /api/venues/{id}/sections/{sectionId}/seats` | Seat ids and coordinates as **compact arrays** (`ids[]`, `x[]`, `y[]`, `z[]`, `facing[]`), cacheable because layout never changes per show | When a section is opened |
| `GET /api/shows/{id}/availability` | Available-seat count per section | Page load (drives the LOD colours) |
| `GET /api/shows/{id}/sections/{sectionId}/status` | Status per seat, as a compact array in the same order as the seat ids | When a section is opened |
| SSE (Phase 5) | Seat status changes, plus section counts | Live |

### 17.7 Performance and asset budgets (🧪 Draft, measured in the Phase 6 spike)

| Item | Target |
|---|---|
| Frame rate | 60 fps on a mid-range laptop; 30+ fps on a mid-range phone |
| Draw calls | Under ~150 in the full-stadium view |
| Stadium model download | Under ~10 MB compressed, loaded after the booking UI is usable |
| Time to usable seat page | The 2D map / section list is usable before the 3D scene finishes loading |
| Memory | Must run alongside the dev stack in 7.8 GB RAM (R1) |
| Small screens | 3D defaults to Lite; the user can turn it on |

### 17.8 Open questions (❓)

| # | Question | Decide by |
|---|---|---|
| Q1 | Roof: open bowl, partial canopy, or full roof structure? | Phase 6 spike |
| Q2 | Day/night switch and weather effects (rain, fog)? | Phase 6 |
| Q3 | Crowd rendering style, and is it worth its cost? | Phase 6 spike |
| Q4 | Custom stadium model from Blender vs a procedurally generated bowl from the same parameters as the seat generator? | Phase 6 spike |
| Q5 | Standing areas (no seat numbers, capacity only)? Changes the hold logic | Before Phase 3 if wanted |
| Q6 | WebGPU renderer as default? | Phase 6 |
| Q7 | Final art direction (realistic vs stylised) and custom effects from future designs | When designs exist |

### 17.9 Decision log

| Date | Decision | Why |
|---|---|---|
| 2026-12-02 | Flagship venue = open-air football stadium in real metres | Most impressive showcase; real scale makes "view from your seat" accurate |
| 2026-12-02 | Keep Next.js; build 3D with Three.js via React Three Fiber | Three.js renders a canvas, it is not an app framework; R3F keeps one React state for 2D UI and 3D |
| 2026-12-02 | World rules locked from Phase 2: metres, pitch-centre origin, y-up, seat-cushion position, `facing_deg` | Coordinates are stored in the database; changing them later needs a data migration |
| 2026-12-02 | Load by section; compact arrays; InstancedMesh + LOD | A 40k–80k seat stadium can't be downloaded or drawn seat-by-seat |

---

## Changelog

| Date | Change |
|---|---|
| 2026-11-20 | Plan v1 created |
| 2026-11-21 | Spring Boot 4.1.x → 4.2.x (4.2.0 is the current stable release on Spring Initializr) |
| 2026-12-02 | Added §17 3D stadium design (living section). Updated S6, §5.2, §6.2, §9 (seat coordinates in metres + `facing_deg`), §10, §11, §13 and §14 to point to it |
| 2026-12-02 | §5.1: Light/Dark/Cinema (theme) and Full/Lite (effects) are now two independent settings instead of one 4-way mode. Seat-status colours are shared tokens |
| 2026-12-04 | §6.1: JWTs are issued and verified with Spring Security's OAuth2 Resource Server (Nimbus) instead of jjwt plus a hand-written filter |
| 2026-12-28 | Login rate limit (step 1.6): Bucket4j buckets keyed by client IP + normalized email, held in memory (Caffeine) until Redis arrives in Phase 3. The backend does not trust `X-Forwarded-For`, because the Next.js rewrite proxy forwards a client-sent header unchanged, which would let an attacker rotate fake IPs. When deploying (Phase 9), put a reverse proxy in front that overwrites `X-Forwarded-For` with the real client IP, then enable `server.forward-headers-strategy` with only that proxy trusted |
