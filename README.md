# LunchLedger

Stop calculating and remembering shared lunch expenses by hand. You pay for lunch, tap what each colleague had, and LunchLedger keeps the *khata*: everyone's share, repayments, and who still owes you.

- **Colleagues**: add, edit, archive or restore the people you eat with. Mark regulars so they're pre-selected. A built-in **Me** entry counts your own food without ever being owed.
- **Restaurants & menus**: save each place's items and prices once, then tap them at the table. Lunches snapshot names and prices, so changing the menu never rewrites history. Custom one-off items and quantities are supported.
- **Expense tracking**: each person's share is calculated automatically, with per-colleague history and daily totals.
- **Payments**: record cash, wallet (eSewa/Khalti…) or bank payments. Payments settle each colleague's **oldest lunches first**, and every lunch share becomes *Unpaid*, *Part paid* or *Paid* automatically. Overpayment becomes credit.
- **Friends & My tabs**: find other users by username or email and send a friend request. Link an accepted friend to one of your colleague entries, and they get a read-only **My tabs** view of what they owe you.
- **Dashboard & reports**: total spent, outstanding, pending payments, today/week/month totals, who owes what, and daily/weekly (Sunday-start)/monthly summaries.

Currency is NPR (Rs.), the timezone is Asia/Kathmandu, and weeks start on Sunday.

## Repository layout

```
backend/    Spring Boot 3.5 (Java 21) REST API · Flyway · JWT + OAuth2 (Google, GitHub)
frontend/   Angular 18 + Angular Material 18 SPA (served by nginx in Docker)
Infra/      docker-compose.yml for Postgres + backend + frontend
PRODUCT.md  Product context · DESIGN.md: the visual system ("Hisab Khata")
```

Each part has its own `.env` (git-ignored) and a committed `.env.example`:

| File | Used by | Contains |
|---|---|---|
| `Infra/.env` | `docker compose` | everything: DB, backend, OAuth, ports |
| `backend/.env` | `./mvnw spring-boot:run` | DB URL, JWT secret, OAuth keys, seed account |
| `frontend/.env` | `ng serve` proxy | `BACKEND_URL` |

## Quick start (Docker, full stack)

```bash
cd Infra
cp .env.example .env          # then set JWT_SECRET (openssl rand -base64 48)
docker compose up -d --build
```

Open http://localhost:4200 and sign in as **progress / progress**. This default client account is created on first start.

Services: frontend on `:4200` (nginx, which proxies `/api` and OAuth to the backend), backend on `:9030`, Postgres on `:5432`.

## Local development

```bash
# 1. Database only
cd Infra && docker compose up -d postgres

# 2. Backend (needs JDK 21)
cd backend
cp .env.example .env          # set JWT_SECRET
./mvnw spring-boot:run        # http://localhost:9030, Flyway creates the schema

# 3. Frontend
cd frontend
cp .env.example .env
npm install
npm start                     # http://localhost:4200, proxies /api to BACKEND_URL
```

Tests: `cd backend && ./mvnw test` covers FIFO payment allocation, lunch status rules, and Sunday-start week bucketing.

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

- **Pull requests** run `.github/workflows/ci.yml` on GitHub-hosted runners: backend tests and the frontend production build.
- **Pushes to `main`** run `.github/workflows/deploy.yml`: the same CI checks, then the backend and frontend images are built on GitHub-hosted runners and pushed to GHCR (`ghcr.io/maharjanprogress/lunchledger-backend|frontend:<commit sha>`). Last, the self-hosted runner `lunch` on the server pulls those images, tags them `:current` and restarts `Infra/docker-compose.prod.yml`. The server never builds. Only the frontend is published, on `127.0.0.1:4200`; Postgres and the backend stay internal. The deploy can also be started by hand from the Actions tab (*Run workflow*).
- **Production settings** live only on the server in `/home/deploy/lunchledger/.env` (mode 600); they are never in git or GitHub. The template is `Infra/.env.prod.example`. The images are built without them; they are only read when the containers start. After editing that file, re-run the deploy, or run `docker compose -f Infra/docker-compose.prod.yml --env-file ~/lunchledger/.env up -d` from a checkout.
- **Rollback:** re-run an older successful *Deploy* run from the Actions tab; its images are still in GHCR.
- **TLS:** certbot renews the certificate automatically (`certbot.timer`, webroot `/var/www/letsencrypt`) and reloads nginx afterwards. Check it with `sudo certbot certificates`. The renewal settings are in `/etc/letsencrypt/renewal/lunch.progress.com.np.conf`.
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

## Roles

Every account has the `CLIENT` role. The `roles` table and JWT role claims are in place so that an `ADMIN` role for monitoring can be added later without schema changes.

## API overview

All endpoints are under `/api` and require `Authorization: Bearer <jwt>`, except `auth/login`, `auth/register` and `auth/providers`.

| Area | Endpoints |
|---|---|
| Auth | `POST auth/register`, `POST auth/login`, `GET auth/providers`, `GET/PUT auth/me`, `POST auth/me/password` |
| Colleagues | `GET/POST colleagues`, `GET/PUT/DELETE colleagues/{id}` (DELETE archives), `POST colleagues/{id}/restore`, `PUT/DELETE colleagues/{id}/link` |
| Restaurants | `GET/POST restaurants`, `GET/PUT/DELETE restaurants/{id}`, `POST restaurants/{id}/items`, `PUT/DELETE restaurants/{id}/items/{itemId}` |
| Lunches | `GET lunches?from&to&restaurantId`, `POST lunches`, `GET/PUT/DELETE lunches/{id}` |
| Payments | `GET payments?from&to&colleagueId`, `POST payments`, `PUT/DELETE payments/{id}` |
| Friends | `GET users/search?q`, `GET friends`, `DELETE friends/{userId}`, `GET/POST friends/requests`, `POST friends/requests/{id}/accept`, `DELETE friends/requests/{id}` |
| Tabs | `GET tabs`, `GET tabs/{id}` (read-only view of entries linked to you) |
| Dashboard | `GET dashboard`, `GET reports/expenses?period=DAILY\|WEEKLY\|MONTHLY&from&to` |
