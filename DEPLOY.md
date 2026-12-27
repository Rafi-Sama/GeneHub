# GeneHub — Deployment Guide & Runbook

This guide documents the live **$0/month production setup** for **GeneHub** and gives copy-paste commands for future updates.

> **Security:** Never commit secrets, passwords, `.env*`, `.neon`, or `*-firebase-adminsdk-*.json` to Git. All live credentials live in platform environment variables and gitignored local files (`.env`, `.env.neon.local`, `.env.vercel.production.local`).

---

## 1. Live Architecture

- **Frontend + Next.js API Routes (Vercel Hobby — Free)**
  - URL: `https://genehub.vercel.app`
  - Team / Project: `rafis-projects-3859ca05/gene-hub`
  - Repo / Branch: `Rafi-Sama/GeneHub` (`main`)

- **Database (Neon Postgres — Free)**
  - Org / Project: `org-divine-meadow-06381863` / `nameless-block-92539416`
  - Branch: `production` (`br-lingering-field-bsjr80ln`)
  - Pooled host (app traffic): `ep-cool-poetry-bsniutoq-pooler.c-7.ap-southeast-1.aws.neon.tech/neondb`
  - Direct host (migrations): `ep-cool-poetry-bsniutoq.c-7.ap-southeast-1.aws.neon.tech/neondb`
  - Schema: 24 tables + `vw_genehub_matrix` view + 10 seeded `reference_genomes` + 14 seeded `known_mutations`

- **Python Microservices (Render — Free, via `render.yaml`)**
  - **Genomics Engine:** `https://genonexus-genomics-engine.onrender.com`
    - Health check: `GET /health` → `{"status":"ok","version":"2.0.0"}`
    - Service ID: `srv-dcok4ccipgvc73fp5h5g`
    - Root dir: `microservices/genomics_engine`
  - **Epidemiology Engine:** `https://genonexus-epidemiology.onrender.com`
    - Health check: `GET /health` → `{"status":"ok","service":"epidemiology"}`
    - Service ID: `srv-dcok4ccipgvc73fp5h50`
    - Root dir: `microservices/epidemiology`

- **Auth (Firebase Auth + Google Sign-In)**
  - Authorized domains must include `genehub.vercel.app` (without `https://`).

---

## 2. Local Dev vs Production Separation

Your local machine keeps environment files strictly separated (all gitignored):

- **`.env`** — Local development (`pnpm dev`). Points `DATABASE_URL` to your **local Docker Postgres** on `localhost:5434/genonexus` so local testing never affects Neon.
- **`.env.neon.local`** — Backup of Neon connection strings (`DATABASE_URL`, `DATABASE_URL_UNPOOLED`, `NEON_BRANCH`, `NEON_BRANCH_ID`, `NEON_FUNCTION_HOST_SUFFIX`).
- **`.env.vercel.production.local`** — Production Vercel env var bundle (ready for import/reference).
- **`.neon`** — Links this directory to your Neon project and `production` branch.

> Local Docker Postgres (`genonexus-postgres`) runs on port **`5434`** (`127.0.0.1:5434:5432`) to avoid conflicting with `5432` and `5433`. `start_all.sh` automatically skips Docker when `DATABASE_URL` points to a remote host like Neon.

---

## 3. Environment Variables Reference

### Vercel (`gene-hub` — Production)
- `NEXT_PUBLIC_APP_URL` = `https://genehub.vercel.app`
- `DATABASE_URL` = `<NEON_POOLED_DATABASE_URL>` *(from `.env.neon.local`, secret)*
- `PYTHON_API_URL` = `https://genonexus-genomics-engine.onrender.com`
- `NEXT_PUBLIC_PYTHON_WS_URL` = `wss://genonexus-genomics-engine.onrender.com` *(config)*
- `EPIDEMIOLOGY_API_URL` = `https://genonexus-epidemiology.onrender.com`
- `SESSION_COOKIE_NAME` = `geno_session`
- `GEMINI_API_KEY`, `GEMINI_MODEL`
- `NEXT_PUBLIC_FIREBASE_API_KEY` *(config — public client key)*
- `NEXT_PUBLIC_FIREBASE_AUTH_DOMAIN`, `NEXT_PUBLIC_FIREBASE_PROJECT_ID`, `NEXT_PUBLIC_FIREBASE_STORAGE_BUCKET`, `NEXT_PUBLIC_FIREBASE_MESSAGING_SENDER_ID`, `NEXT_PUBLIC_FIREBASE_APP_ID` *(config)*
- `FIREBASE_PROJECT_ID`, `FIREBASE_CLIENT_EMAIL`, `FIREBASE_PRIVATE_KEY` *(secret)*

### Render (`genonexus-genomics-engine`)
- `PYTHON_VERSION` = `3.11.9`
- `DATABASE_URL` = `<NEON_POOLED_DATABASE_URL>`
- `ALLOWED_ORIGINS` = `https://genehub.vercel.app` *(no trailing slash)*

### Render (`genonexus-epidemiology`)
- `PYTHON_VERSION` = `3.11.9`
- `ALLOWED_ORIGINS` = `https://genehub.vercel.app` *(no trailing slash)*

### Firebase Console
- **Authentication → Settings → Authorized domains:** add `genehub.vercel.app`

---

## 4. What Was Changed for Deployment Readiness

- [src/app/api/outbreak/route.ts](src/app/api/outbreak/route.ts): Uses `EPIDEMIOLOGY_API_URL` instead of hardcoded `http://127.0.0.1:8001`.
- [middleware.ts](middleware.ts): Dynamically adds `PYTHON_API_URL`, `NEXT_PUBLIC_PYTHON_WS_URL`, and `EPIDEMIOLOGY_API_URL` origins to CSP `connect-src`.
- [microservices/genomics_engine/main.py](microservices/genomics_engine/main.py): Added `CORSMiddleware` reading `ALLOWED_ORIGINS`.
- [microservices/epidemiology/main.py](microservices/epidemiology/main.py): Trimmed `ALLOWED_ORIGINS` and added `GET /health`.
- [src/hooks/useCollabWebSocket.ts](src/hooks/useCollabWebSocket.ts) & [src/components/dashboard/GlobalChatManager.tsx](src/components/dashboard/GlobalChatManager.tsx): Strip trailing slashes from `NEXT_PUBLIC_PYTHON_WS_URL`.
- [src/lib/db.ts](src/lib/db.ts): Auto-enables SSL for `neon.tech` / `sslmode=require` in both dev and prod, with pool limits (`max: 10`, `idleTimeoutMillis: 30_000`, `connectionTimeoutMillis: 10_000`).
- [database/migrations/genomics_engine_v2.sql](database/migrations/genomics_engine_v2.sql) & [database/migrations/outbreak_forecasts.sql](database/migrations/outbreak_forecasts.sql): Guarded `GRANT ... TO geno` with `IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'geno')` so migrations work on both Neon and local Docker.
- [render.yaml](render.yaml): Render Blueprint defining both Python free-tier services (`genehub-*` after next push).
- [start_all.sh](start_all.sh): Reads `DB_HOST` / `DB_PORT` from `.env`, skips Docker for remote DBs, fails fast on Docker port conflicts, and invokes `next dev` directly (no recursion with `pnpm dev`).
- [package.json](package.json) & [.npmrc](.npmrc): Added `pnpm dev`, `pnpm dev:web`, and `pnpm check` (`tsc`, `jest`, `genomics_engine` pytest, `epidemiology` pytest).

---

## 5. Installed CLIs

All three CLIs are installed on this machine:
- `neon` (`neon login` / `neon deploy`)
- `vercel` (`vercel login`)
- `render` (`render login`, workspace `tea-dcojri4s728c739c4msg`)

---

## 6. Common Update Workflows

### Normal code deploy
```bash
pnpm check
pnpm build
git add -A
git commit -m "Describe your change"
git push origin main
```
Both **Vercel** (frontend) and **Render** (Python services) auto-deploy on push to `main`.

### Run a new SQL migration on Neon
Always use **`DATABASE_URL_UNPOOLED`** (direct connection, **not** `-pooler`):
```bash
set -a; source .env.neon.local; set +a
psql "$DATABASE_URL_UNPOOLED" -f database/migrations/<new_migration>.sql
```

### Update a Vercel env var & redeploy
```bash
printf '%s' '<VALUE>' | vercel env add <KEY> --environment production --yes --force
# For NEXT_PUBLIC_* keys, include: --type config
vercel ls gene-hub
vercel redeploy <DEPLOYMENT_URL> --environment production
```

### Check Render status / restart / logs
```bash
render services
render deploys list srv-dcok4ccipgvc73fp5h5g   # genomics engine
render deploys list srv-dcok4ccipgvc73fp5h50   # epidemiology
render logs -r srv-dcok4ccipgvc73fp5h5g
render restart srv-dcok4ccipgvc73fp5h50
```
*(Render CLI `v2.46.1` does not have an env-var subcommand — edit `ALLOWED_ORIGINS` and `DATABASE_URL` in the Render Dashboard.)*

### Quick health check for all 3 live services
```bash
curl -sS -o /dev/null -w "Vercel /: %{http_code}\n" https://genehub.vercel.app/
curl -sS -o /dev/null -w "Vercel /login: %{http_code}\n" https://genehub.vercel.app/login
curl -sS https://genonexus-genomics-engine.onrender.com/health; echo
curl -sS https://genonexus-epidemiology.onrender.com/health; echo
```

---

## 7. Free-Tier Gotchas & Troubleshooting

- **Render sleep / slow first request:** Free services sleep after 15 minutes of inactivity and take ~50 seconds to wake up. Open the app ~1 minute before a demo.
- **Lockfiles:** Keep only one lockfile in Git (`package-lock.json` is tracked; remove untracked `pnpm-lock.yaml` if Vercel ever warns about mixed lockfiles).
- **Render service names:** Pushing the updated `render.yaml` (`genehub-*`) will sync with your Blueprint only if you re-import/rename; your existing `genonexus-*.onrender.com` URLs continue working fine as-is.
- **Local `pg` SSL warning:** Node `pg` logs a deprecation notice recommending `sslmode=verify-full` for future `pg` v9 compatibility; current connections work normally.
- **Rotating the Neon DB password:** If a Neon connection string is ever pasted in chat or logs, rotate the password in **Neon Console → Roles**, then update `DATABASE_URL` in `.env.neon.local`, **Vercel**, and **Render** (`genonexus-genomics-engine`).
