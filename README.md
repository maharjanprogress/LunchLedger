# LunchLedger

Stop calculating and remembering shared lunch expenses by hand. You pay for lunch, tap what each colleague had, and LunchLedger keeps the *khata*: everyone's share, repayments, and who still owes you.

- **Colleagues**: add, edit, archive or restore the people you eat with. Mark regulars so they're pre-selected. A built-in **Me** entry counts your own food without ever being owed.
- **Restaurants & menus**: save each place's items and prices once, then tap them at the table. Lunches snapshot names and prices, so changing the menu never rewrites history. Custom one-off items and quantities are supported.
- **Expense tracking**: each person's share is calculated automatically, with per-colleague history and daily totals.
- **Payments**: record cash, wallet (eSewa/Khalti…) or bank payments. Payments settle each colleague's **oldest lunches first**, and every lunch share becomes *Unpaid*, *Part paid* or *Paid* automatically. Overpayment becomes credit.
- **Tab handovers**: move part of someone's balance onto other colleagues (or yourself), from their colleague page. While recording a lunch you can also hand over part of one person's share right in their card: Kapil's Rs. 200 dish, Babita takes Rs. 90, so Kapil pays Rs. 110 and Babita Rs. 90. A handover made on a lunch pays off that lunch's share (not the oldest one), is dated the lunch date, and is changed only by editing the lunch. Your own food can be handed over this way too.
- **Activity emails**: a colleague linked to a friend's account gets an email when you record a lunch they're on, edit one so their part changes, record/change/remove a payment from them, or make/change/undo a handover that involves them. Each email gives their part and what they owe you in total now. They can turn these off under Profile.
- **Friends & My tabs**: find other users by username or email and send a friend request. Link an accepted friend to one of your colleague entries, and they get a read-only **My tabs** view of what they owe you. Both people get an email when a request is sent and when it's accepted.
- **Accounts**: sign up with a username, email and password, confirmed by a 6-digit code sent to the email (the account is only created once the code is entered), or with Google/GitHub. Forgot your password? Enter your username or email and set a new one with an emailed code.
- **Payment QR codes**: upload up to five eSewa/Khalti/bank QR images with a label and optional details. Friends who have a tab with you see them on their tab and can scan to pay.
- **Automatic payment checks (optional, Gmail)**: connect the Gmail inbox that receives your bank's alerts. LunchLedger reads only alerts from senders you list, received after you set it up, and records a payment when the remarks say e.g. `lunchledger ram90`. Anything doubtful waits in a **Needs review** list. Payers can press "I've paid, check now" on their tab.
- **Dashboard & reports**: total spent, outstanding, pending payments, today/week/month totals, who owes what, and daily/weekly (Sunday-start)/monthly summaries.

Currency is NPR (Rs.), the timezone is Asia/Kathmandu, and weeks start on Sunday.

## Repository layout

```
backend/       Spring Boot 3.5 (Java 21) REST API · Flyway · JWT + OAuth2 (Google, GitHub)
mail-service/  Spring Boot 3.5 (Java 21) Kafka consumer that sends emails through Resend
frontend/      Angular 18 + Angular Material 18 SPA (served by nginx in Docker)
Infra/         docker-compose.yml for Postgres + Kafka + backend + mail-service + frontend
PRODUCT.md  Product context · DESIGN.md: the visual system ("Hisab Khata")
```

Each part has its own `.env` (git-ignored) and a committed `.env.example`:

| File | Used by | Contains |
|---|---|---|
| `Infra/.env` | `docker compose` | everything: DB, backend, OAuth, ports |
| `backend/.env` | `./mvnw spring-boot:run` | DB URL, JWT secret, OAuth keys, seed account, Kafka address |
| `mail-service/.env` | `./mvnw spring-boot:run` | Kafka address, Resend API key, sender |
| `frontend/.env` | `ng serve` proxy | `BACKEND_URL` |

## Quick start (Docker, full stack)

```bash
cd Infra
cp .env.example .env          # then set JWT_SECRET (openssl rand -base64 48)
docker compose up -d --build
```

Open http://localhost:4200 and sign in as **progress / progress**. This default client account is created on first start.

Services: frontend on `:4200` (nginx, which proxies `/api` and OAuth to the backend), backend on `:9030`, Postgres on `:5432`, Kafka on `:9092`. The mail service has no port. Without `RESEND_API_KEY` it writes each email to its log instead of sending it (`docker compose logs -f mail-service`).

## Local development

```bash
# 1. Database and Kafka
cd Infra && docker compose up -d postgres kafka

# 2. Backend (needs JDK 21)
cd backend
cp .env.example .env          # set JWT_SECRET
./mvnw spring-boot:run        # http://localhost:9030, Flyway creates the schema

# 3. Frontend
cd frontend
cp .env.example .env
npm install
npm start                     # http://localhost:4200, proxies /api to BACKEND_URL

# 4. Mail service (optional; without it, emails wait in Kafka until it runs)
cd mail-service
cp .env.example .env          # leave RESEND_API_KEY blank to only log emails
./mvnw spring-boot:run
```

To run the backend without Kafka, set `MAIL_ENABLED=false` in `backend/.env`. Sign-up and password-reset codes are then written to the backend log (`Mail is disabled, so here is the … code for …`).

Tests: `cd backend && ./mvnw test` covers FIFO payment allocation, tab handovers (limits, who gets charged, what a handover paid off), lunch status rules, Sunday-start week bucketing, which friend-request email goes to whom, sign-up and password-reset codes (limits, wrong tries, expiry), signing out other devices, handovers made on a lunch (limits, which share they pay off, Me as the giver), who gets which activity email, and Gmail payment tracking (alert parsing, sender authentication, processing each email once, leases, cooldowns, the Gmail authorization) and payment QR access. The integration tests need Docker running: they start their own Postgres with Testcontainers. `cd mail-service && ./mvnw test` covers rendering (including the lunch, payment, handover and Gmail emails), Resend error handling, skipping expired codes, and the Kafka path (retries and dead letters) against an embedded broker. `cd frontend && npx ng test --watch=false --browsers=ChromeHeadless` runs the frontend unit tests (set `CHROME_BIN` if Chrome isn't found).

## Email (Kafka + Resend)

```
backend ──(after commit)──▶ Kafka topic email.send ──▶ mail-service ──▶ Resend API ──▶ inbox
                                                           │ fails for good
                                                           ▼
                                                    email.send.DLT
```

- **What is sent:** a friend request emails the person who received it (`friend-request-received`). An acceptance emails the person who sent the request (`friend-request-accepted`). This includes the case where sending a request back accepts the pending one automatically. Declines, cancellations and unfriending send nothing.
- **Activity emails** (`lunch-activity`, `payment-activity`, `handover-activity`) go to colleagues linked to an account whose owner has *Activity emails* on (Profile, stored as `users.activity_emails`), never to "Me". A new lunch emails everyone on it or taking part of it; an edit only those whose part changed (including people added or taken off); a deleted lunch emails nobody. Payments email the payer when recorded, when amount/date/method change, or when removed. A handover from a colleague's page emails the giver and each taker whose part changed. Services publish an event inside their transaction (`activity/ActivityEvents`); `activity/ActivityEmailListener` picks it up on a background thread after commit and `activity/ActivityEmails` reads the committed state, works out each person's part and balance, and queues the emails. Saving never waits for any of this.
- **Codes:** sign-up sends `email-verification`, forgot password sends `password-reset`. The code is in the subject. These are not fire-and-forget: the backend waits up to 5 seconds for Kafka to take the email and, if it can't, rolls back and answers `503 We couldn't send the email right now`. Each carries `expiresAt`; the mail service skips one whose code has expired (e.g. after an outage or its retries).
- **Backend:** `friend/FriendEmails` picks the template and its values; `notification/KafkaEmailForwarder` publishes the JSON only after the transaction commits, on a background thread. If Kafka is down the request still succeeds: the producer holds the email for up to 30 seconds, then logs `Could not queue … email` and drops it.
- **Message** (`EmailMessage`, a copy in each project): `{"id", "template", "to", "data": {…}, "createdAt"}`, keyed by recipient. `id` is a UUID and doubles as Resend's `Idempotency-Key`, so a redelivered message is never sent twice.
- **Mail service:** owns the wording. Templates are in `mail-service/src/main/resources/templates/email/`: an `.html` file (the ledger-sheet look from DESIGN.md, inline styles) and a `.txt` plain-text part for each, sharing `layout.html`. Sender: `MAIL_FROM` (default `LunchLedger <noreply@progress.com.np>`).
- **Failures:** network errors, 5xx, 429 and 409 from Resend are retried after 2, 4, 8, 16 and 30 seconds. Invalid messages and other 4xx (bad key, unverified domain) are not retried. Either way the message then goes, unchanged, to `email.send.DLT`. Reserved addresses such as the seed account's `progress@lunchledger.local` are skipped without sending.
- **Add an email:** add a constant to `mail-service/…/template/EmailTemplate.java` with its required values, add `<key>.html` and `<key>.txt`, then publish an `EmailMessage` with that key from the backend.
- **Look at the dead letters** (production):
  ```bash
  docker compose -f Infra/docker-compose.prod.yml --env-file ~/lunchledger/.env exec kafka \
    /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic email.send.DLT --from-beginning --timeout-ms 5000
  ```
- **Resend:** `progress.com.np` is verified in Resend; its DKIM/SPF/MX records (`resend._domainkey`, `send`) are in Netlify DNS. Kafka keeps messages for 7 days and stores them in the `kafkadata` volume.

## Public pages and SEO

Signed-out visitors get a landing page at `/`. Signed-in users still get the dashboard there.

- **Pre-rendered:** `/`, `/login` and `/register` (listed in `frontend/prerender-routes.txt`) are rendered to HTML by `ng build`, so search engines and link previews see real content without running JavaScript. The browser then hydrates that HTML. Every other route is client-only.
- **Output:** the build writes `index.html` (the landing page), `login/index.html` and `register/index.html`, plus the plain app shell `index.csr.html`. `frontend/nginx.conf.template` serves a pre-rendered file when there is one and falls back to the shell.
- **Tags:** each public route sets its title and `data.seo` description in `app.routes.ts`. `core/seo.ts` turns these into the description, canonical, robots and Open Graph tags. Routes without `data.seo` are marked `noindex`.
- **Build-time code:** components on the public pages also run in Node during the build, where `localStorage`, `window` and the API don't exist. Guard browser-only code with `isPlatformBrowser`, as `AuthService` and `OAuthButtonsComponent` do.
- **The site address** is written in `core/seo.ts` (`SITE_URL`), `src/index.html` (Open Graph and structured data), `public/robots.txt`, `public/sitemap.xml` and the preview card. If the domain changes, update all of them and re-render the card (`frontend/branding/README.md`).
- **Search consoles:** submit `https://lunch.progress.com.np/sitemap.xml` in Google Search Console and Bing Webmaster Tools, which need the site owner to verify the domain.

## Production & CI/CD

Live at **https://lunch.progress.com.np**. DNS for `progress.com.np` is at Netlify (DNS only, no proxy), so the host nginx terminates TLS itself with a Let's Encrypt certificate and forwards to the app. The old address, `lunch.progressproject.dpdns.org` (Cloudflare-proxied), permanently redirects there.

- **Pull requests** run `.github/workflows/ci.yml` on GitHub-hosted runners: backend tests (the integration tests start Postgres with Testcontainers, so they need Docker), mail-service tests, frontend unit tests (Karma, headless Chrome) and the frontend production build.
- **Pushes to `main`** run `.github/workflows/deploy.yml`: the same CI checks, then the backend, mail-service and frontend images are built on GitHub-hosted runners and pushed to GHCR (`ghcr.io/maharjanprogress/lunchledger-backend|mail-service|frontend:<commit sha>`). Last, the self-hosted runner `lunch` on the server pulls those images, tags them `:current` and restarts `Infra/docker-compose.prod.yml`. The server never builds. Only the frontend is published, on `127.0.0.1:4200`; Postgres, Kafka, the backend and the mail service stay internal. The deploy can also be started by hand from the Actions tab (*Run workflow*).
- **Production settings** live only on the server in `/home/deploy/lunchledger/.env` (mode 600); they are never in git or GitHub. The template is `Infra/.env.prod.example`. The images are built without them; they are only read when the containers start. After editing that file, re-run the deploy, or run `docker compose -f Infra/docker-compose.prod.yml --env-file ~/lunchledger/.env up -d` from a checkout.
- **Rollback:** re-run an older successful *Deploy* run from the Actions tab; its images are still in GHCR.
- **TLS:** certbot renews the certificate automatically (`certbot.timer`, webroot `/var/www/letsencrypt`) and reloads nginx afterwards. Check it with `sudo certbot certificates`. The renewal settings are in `/etc/letsencrypt/renewal/lunch.progress.com.np.conf`.
- **Email in production** needs `RESEND_API_KEY` in `/home/deploy/lunchledger/.env`. Without it the mail service only logs emails. Check it with `docker compose -f Infra/docker-compose.prod.yml --env-file ~/lunchledger/.env logs --tail=50 mail-service`.
- **Memory:** the server has 3.7 GB of RAM shared with other sites. JVM heaps are capped in `docker-compose.prod.yml` (backend 384 MB, Kafka 256 MB, mail service 128 MB), and a 2 GB swap file (`/swapfile`, in `/etc/fstab`, `vm.swappiness=10` in `/etc/sysctl.d/99-swap.conf`) absorbs spikes.
- **Server pieces:** the nginx site is `/etc/nginx/sites-available/lunchledger.conf`, and the runner service is `actions.runner.maharjanprogress-LunchLedger.lunch` (`sudo ./svc.sh status` in `~/actions-runner-lunch`).

## Google / GitHub sign-in

OAuth buttons appear only once a provider's keys are set. Leave a pair blank to hide that button.

1. Create an OAuth app:
   - Google: Google Cloud Console → APIs & Services → Credentials → OAuth client ID (Web).
   - GitHub: Settings → Developer settings → OAuth Apps.
2. Register the redirect URI. It is on the **frontend** origin, because the frontend proxies to the backend:
   - Local: `http://localhost:4200/login/oauth2/code/google` and `http://localhost:4200/login/oauth2/code/github`
   - Production: `https://lunch.progress.com.np/login/oauth2/code/google` and `https://lunch.progress.com.np/login/oauth2/code/github`
3. Put the keys in `Infra/.env` (Docker), `backend/.env` (local) or `/home/deploy/lunchledger/.env` on the server (production): `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `GITHUB_CLIENT_ID`, `GITHUB_CLIENT_SECRET`. Then restart the backend.

If an OAuth email matches an existing account, the provider is linked to that account. Otherwise a new client account is created with a generated username, which the user can change under Profile.

## Email codes

Sign-up and password reset use 6-digit codes sent by email (`backend/…/auth/code/`).

- **Sign-up:** `register` checks the details and emails a code; the details wait in `email_codes` with the password already hashed. `register/verify` creates the account and signs in. An unverified sign-up never holds a username or email. Every account that exists has a verified email (OAuth emails are verified by the provider, and accounts from before codes existed count as verified), so `users` has no "verified" flag.
- **Password reset:** `password/forgot` takes a username or email and always answers the same way, whether or not the account exists, so it can't be used to find accounts. `password/reset` takes the code and the new password, signs in, and signs out every other device. It works for Google/GitHub-only accounts too, which gives them a password.
- **Limits** (`app.email-codes` in `application.yml`): a code works for 10 minutes; only the newest code for an address works; 5 wrong tries void it; one code per address per 60 seconds and 5 per hour. Codes are stored as an HMAC keyed by the JWT secret, never in plain text. Rows older than a day are deleted hourly.
- **Signing out other devices:** `users.token_version` is in every JWT (`ver`). A password reset or change bumps it, so older tokens stop working; the device that made the change gets a new token.

## Payment QR codes and Gmail payment tracking

**QR codes** are stored on disk, not in Postgres: `UPLOAD_DIR` (`/app/data/uploads` in Docker, on the `uploads` volume). Only PNG, JPEG and WebP up to 1 MB are accepted, checked by their bytes, not their name. Images are served only to the owner and to friends linked to one of the owner's colleague entries.

**Gmail tracking** is a separate, opt-in Google authorization. Google sign-in is unchanged and still asks only for `profile email`. Connecting Gmail asks for `gmail.readonly` alone, with PKCE and a state value tied to the browser by a short-lived cookie. The refresh token is encrypted (AES-256-GCM, key from `GMAIL_TOKEN_KEY`) and bound to the user. Disconnecting revokes it at Google.

How an alert is handled, on every check (every 15 minutes or more, per user):

1. Only email **from the listed senders** and **received after setup** is fetched. After a Disconnect, a new connection starts from a new setup time. After an error (expired or revoked access), reconnecting catches up the gap.
2. Each Gmail message id is processed **once**. A unique key per user and message, and another on payments, makes a second insert fail even if two servers race; each message is handled in its own transaction.
3. A payment is recorded automatically only if all of these hold. Otherwise the email goes to **Needs review** with the reason and amount; the email body is never stored.
   - Gmail's own `Authentication-Results` header shows DMARC or aligned DKIM passed for the sender's domain. SPF alone isn't enough, and headers the sender wrote are ignored.
   - It is clearly a credit, in NPR, with exactly one amount, at most `GMAIL_MAX_AUTO_AMOUNT` (default 100000).
   - The remarks hold one of the owner's keywords followed by the username of exactly one accepted friend linked to one of their colleague entries.
4. Credits with no keyword are ignored for senders whose alerts show remarks. For senders that don't show remarks (some banks), every credit goes to review.

Checks run from a one-minute scheduler. Each connection is leased in Postgres (`FOR UPDATE SKIP LOCKED`), so several backend instances never check the same inbox at once. "Check now" (the owner's, and the payer's "I've paid") shares one 2-minute cooldown per inbox. `GMAIL_SCHEDULER_ENABLED=false` turns the scheduler off on an instance.

Emails: a recorded payment sends the payer the usual payment activity email (unless they turned activity emails off). The owner gets "Gmail checks stopped" once per disconnect, and at most one "needs review" email per check.

### Google Cloud setup

It uses the same OAuth client as Google sign-in (project *LunchLedger*). The Gmail API must be enabled, and `.../auth/gmail.readonly` must be listed on the consent screen.

1. **Credentials → OAuth 2.0 Client → Authorized redirect URIs**, add:
   - `https://lunch.progress.com.np/api/gmail/oauth/callback`
   - `http://localhost:4200/api/gmail/oauth/callback` (local)
2. **Consent screen in Testing mode:** only accounts listed under *Test users* can connect Gmail (sign-in itself is unaffected), and Google expires their refresh tokens after **7 days**. LunchLedger then shows "reconnect Gmail" and emails the owner; reconnecting catches up the gap.
3. **To publish to everyone:** `gmail.readonly` is a *restricted* scope. Publishing needs Google's verification: a privacy policy, a homepage, a demo video and an annual third-party security assessment (CASA). Until verified, users see an "unverified app" warning, and at most 100 users can connect.

### Server setup

- Set `GMAIL_TOKEN_KEY` in `/home/deploy/lunchledger/.env` (generate with `openssl rand -base64 48`). Keep it stable: changing it makes everyone reconnect. Without it, the settings page says checks aren't set up.
- QR images live on the `uploads` Docker volume; include it in backups.
- Both the container's nginx and the host nginx (`/etc/nginx/sites-available/lunchledger.conf`) allow 2 MB request bodies (`client_max_body_size 2m;`); without that, uploads close to 1 MB would be rejected before reaching the app.

## Roles

Every account has the `CLIENT` role. The `roles` table and JWT role claims are in place so that an `ADMIN` role for monitoring can be added later without schema changes.

## API overview

All endpoints are under `/api` and require `Authorization: Bearer <jwt>`, except `auth/login`, `auth/register` (and `register/resend`, `register/verify`), `auth/password/forgot`, `auth/password/reset` and `auth/providers`.

| Area | Endpoints |
|---|---|
| Auth | `POST auth/register` (emails a code), `POST auth/register/resend`, `POST auth/register/verify` (creates the account), `POST auth/login`, `POST auth/password/forgot`, `POST auth/password/reset`, `GET auth/providers`, `GET/PUT auth/me`, `PUT auth/me/emails` (`{"activityEmails": bool}`), `POST auth/me/password` |
| Colleagues | `GET/POST colleagues`, `GET/PUT/DELETE colleagues/{id}` (DELETE archives), `POST colleagues/{id}/restore`, `PUT/DELETE colleagues/{id}/link` |
| Restaurants | `GET/POST restaurants`, `GET/PUT/DELETE restaurants/{id}`, `POST restaurants/{id}/items`, `PUT/DELETE restaurants/{id}/items/{itemId}` |
| Lunches | `GET lunches?from&to&restaurantId`, `POST lunches`, `GET/PUT/DELETE lunches/{id}` (the body's `handovers: [{fromColleagueId, parts: [{colleagueId, amount}]}]` replaces the lunch's handovers) |
| Handovers | `POST handovers`, `GET/PUT/DELETE handovers/{id}` (PUT/DELETE refuse a handover made on a lunch) |
| Payments | `GET payments?from&to&colleagueId`, `POST payments`, `PUT/DELETE payments/{id}` |
| Friends | `GET users/search?q`, `GET friends`, `DELETE friends/{userId}`, `GET/POST friends/requests`, `POST friends/requests/{id}/accept`, `DELETE friends/requests/{id}` |
| Tabs | `GET tabs`, `GET tabs/{id}` (read-only view of entries linked to you, with the owner's QR codes), `POST tabs/{id}/check-payment` |
| Payment QR | `GET/POST payment-qr` (multipart: `label`, `details`, `file`), `PUT/DELETE payment-qr/{id}`, `GET payment-qr/{id}/image` |
| Gmail | `GET gmail`, `PUT gmail/settings`, `POST gmail/connect`, `GET gmail/oauth/callback` (public; Google returns here), `DELETE gmail/connection`, `POST gmail/sync`, `GET gmail/messages`, `GET gmail/review/count`, `POST gmail/review/{id}/record`, `POST gmail/review/{id}/dismiss` |
| Dashboard | `GET dashboard`, `GET reports/expenses?period=DAILY\|WEEKLY\|MONTHLY&from&to` |
