# Deploying NEU Social on a VPS

This guide deploys **PostgreSQL**, **Spring Boot**, and the **React frontend** (served by Caddy with automatic HTTPS) using `docker-compose.prod.yaml`.

## 1. Test the production build locally (optional)

1. Copy `.env.example` to `.env`:
   ```bash
   cp .env.example .env
   ```
2. Edit `.env` and fill in `POSTGRES_PASSWORD`, `ADMIN_PASSWORD`, and a Base64 `JWT_SECRET` (you can generate one with `openssl rand -base64 64 | tr -d '\n'`). Leave `SITE_ADDRESS=:80` and `WS_ALLOWED_ORIGINS=http://localhost,http://localhost:*`.
3. Build and start:
   ```bash
   docker compose -f docker-compose.prod.yaml up -d --build
   ```
4. Open `http://localhost` in your browser.
5. Stop when finished testing:
   ```bash
   docker compose -f docker-compose.prod.yaml down
   ```

## 2. Provision a VPS

- **Recommended spec:** Ubuntu 24.04 LTS, **2 GB RAM**, 20+ GB disk, **Singapore** region.
- **Open firewall ports:** `22` (SSH), `80` (HTTP), and `443` (HTTPS, TCP + UDP).
  - Do **not** expose port `5432` or `8081` publicly; `docker-compose.prod.yaml` keeps Postgres and the backend internal to Docker.
- *(Recommended)* Point a domain (e.g. a Namecheap `.me` from GitHub Student Pack or a free DuckDNS subdomain) `A` record to your VPS public IP.

## 3. Install Docker on the VPS

SSH into the server and install Docker + the Compose plugin:

```bash
curl -fsSL https://get.docker.com | sh
sudo usermod -aG docker $USER
newgrp docker
```

## 4. Clone, configure, and launch

```bash
git clone <your-repo-url> neu-social
cd neu-social
cp .env.example .env
```

Generate a strong Base64 `JWT_SECRET`:

```bash
openssl rand -base64 64 | tr -d '\n'; echo
```

Edit `.env` (`nano .env`) and set:

- `SITE_ADDRESS=your-domain.com` (or `:80` if accessing by raw IP without HTTPS)
- `WS_ALLOWED_ORIGINS=https://your-domain.com` (or `http://<your-vps-ip>` if IP-only)
- `POSTGRES_PASSWORD`, `JWT_SECRET`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`
- `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM` (e.g. Gmail App Password or Brevo)
- `REGISTRATION_EMAIL_DOMAINS` (keep `st.neu.edu.vn,neu.edu.vn` for NEU-only sign-ups, or leave empty to allow any email)

Start the stack:

```bash
docker compose -f docker-compose.prod.yaml up -d --build
```

Check container health and logs:

```bash
docker compose -f docker-compose.prod.yaml ps
docker compose -f docker-compose.prod.yaml logs -f backend web
```

When using a real domain, Caddy automatically obtains and renews a free Let's Encrypt HTTPS certificate on first boot.

## 5. Updating after code changes

```bash
git pull
docker compose -f docker-compose.prod.yaml up -d --build
```

PostgreSQL data (`pgdata`), uploaded files (`uploads`), and TLS certificates (`caddy_data`) live in named Docker volumes and are preserved across rebuilds.

## 6. Backups

Back up the database:

```bash
docker compose -f docker-compose.prod.yaml exec -T db pg_dump -U neu neu_social > backup-$(date +%F).sql
```
