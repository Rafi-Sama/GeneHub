#!/usr/bin/env bash
set -e

# GeneHub - Full Stack Launcher for Linux/macOS

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PYTHON_EXEC="$ROOT_DIR/.venv/bin/python"

if [ ! -f "$PYTHON_EXEC" ]; then
    echo "Virtual environment not found at $ROOT_DIR/.venv. Creating..."
    if command -v uv >/dev/null 2>&1; then
        uv venv --python 3.11 "$ROOT_DIR/.venv"
        uv pip install -r "$ROOT_DIR/microservices/genomics_engine/requirements.txt" \
                       -r "$ROOT_DIR/microservices/epidemiology/requirements.txt" \
                       --python "$PYTHON_EXEC"
    else
        python3 -m venv "$ROOT_DIR/.venv"
        "$PYTHON_EXEC" -m pip install -r "$ROOT_DIR/microservices/genomics_engine/requirements.txt" \
                                     -r "$ROOT_DIR/microservices/epidemiology/requirements.txt"
    fi
fi

if [ ! -f "$ROOT_DIR/.env" ] && [ -f "$ROOT_DIR/env.download" ]; then
    echo "Copying env.download to .env..."
    cp "$ROOT_DIR/env.download" "$ROOT_DIR/.env"
fi

echo "============================================"
echo "  GENEHUB - Starting All Services"
echo "============================================"
echo ""

# ---- 0. Database Check & Docker Startup ----
# Extract DB port from .env DATABASE_URL (fallback 5434 if unset)
if [ -f "$ROOT_DIR/.env" ]; then
    ENV_DB_URL="$(sed -n 's/^DATABASE_URL=//p' "$ROOT_DIR/.env" | head -n 1 | tr -d '\r"'"'"'')"
    if [ -n "$ENV_DB_URL" ]; then
        export DATABASE_URL="$ENV_DB_URL"
    fi
fi
DB_HOST="$(python3 -c 'import os, urllib.parse as u; p = u.urlparse(os.environ.get("DATABASE_URL", "")).hostname; print(p or "127.0.0.1")' 2>/dev/null || echo 127.0.0.1)"
DB_PORT="$(python3 -c 'import os, urllib.parse as u; p = u.urlparse(os.environ.get("DATABASE_URL", "")).port; print(p or 5432)' 2>/dev/null || echo 5432)"

is_local_db() {
    case "$DB_HOST" in
        127.0.0.1|localhost|"::1"|"") return 0 ;;
        *) return 1 ;;
    esac
}

is_postgres_running() {
    (exec 3<>/dev/tcp/127.0.0.1/"$DB_PORT") 2>/dev/null && return 0 || return 1
}

ensure_database() {
    if ! is_local_db; then
        echo "[0/3] ✓ Using remote PostgreSQL ($DB_HOST)."
        return 0
    fi

    if is_postgres_running; then
        echo "[0/3] ✓ PostgreSQL is already running on port $DB_PORT."
        return 0
    fi

    echo "[0/3] PostgreSQL is not running on port $DB_PORT. Checking Docker..."
    if ! command -v docker >/dev/null 2>&1; then
        echo "⚠️  Warning: Docker is not installed. Please start PostgreSQL manually on port $DB_PORT."
        return 1
    fi

    DOCKER_BIN="docker"

    # Check if docker command works
    if ! $DOCKER_BIN info >/dev/null 2>&1; then
        # Check if service is inactive
        if command -v systemctl >/dev/null 2>&1 && [ "$(systemctl is-active docker 2>/dev/null)" != "active" ]; then
            echo "Docker service is inactive. Starting Docker service (requires sudo)..."
            sudo systemctl start docker || true
        fi

        # If still can't connect, fix socket permissions or fallback to sudo docker
        if ! $DOCKER_BIN info >/dev/null 2>&1; then
            if [ -S /var/run/docker.sock ]; then
                sudo chmod 666 /var/run/docker.sock 2>/dev/null || true
            fi
        fi

        if ! $DOCKER_BIN info >/dev/null 2>&1; then
            if sudo docker info >/dev/null 2>&1; then
                DOCKER_BIN="sudo docker"
            fi
        fi
    fi

    if ! $DOCKER_BIN info >/dev/null 2>&1; then
        echo "⚠️  Warning: Cannot connect to Docker daemon."
        echo "   Please grant docker socket permissions with:"
        echo "     sudo chmod 666 /var/run/docker.sock"
        echo "   (or log out and log back in for docker group to apply)."
        return 1
    fi

    # Wait briefly if Docker just auto-started genonexus-postgres or another service
    if is_postgres_running; then
        echo "[0/3] ✓ PostgreSQL is already running on port $DB_PORT."
        return 0
    fi

    # Check if genonexus-postgres container exists
    if $DOCKER_BIN ps -a --format '{{.Names}}' | grep -q '^genonexus-postgres$'; then
        if [ "$($DOCKER_BIN inspect -f '{{.State.Running}}' genonexus-postgres 2>/dev/null)" != "true" ]; then
            echo "Starting existing 'genonexus-postgres' container..."
            if ! $DOCKER_BIN start genonexus-postgres >/dev/null; then
                echo "⚠️  Failed to start 'genonexus-postgres' (is port $DB_PORT already allocated by another container?)."
                echo "   Skipping database wait so remaining services can start."
                return 1
            fi
        else
            echo "Container 'genonexus-postgres' is already running."
        fi
    else
        echo "Creating and starting 'genonexus-postgres' container (PostgreSQL 16) on port $DB_PORT..."
        if ! $DOCKER_BIN run -d \
            --name genonexus-postgres \
            -p "127.0.0.1:${DB_PORT}:5432" \
            -e POSTGRES_USER=geno \
            -e POSTGRES_PASSWORD=geno \
            -e POSTGRES_DB=genonexus \
            -v genonexus_postgres_data:/var/lib/postgresql/data \
            postgres:16 >/dev/null; then
            echo "⚠️  Failed to create 'genonexus-postgres' on port $DB_PORT."
            return 1
        fi
    fi

    echo "Waiting for PostgreSQL database to be ready on port $DB_PORT..."
    local READY=0
    for i in {1..30}; do
        if $DOCKER_BIN exec genonexus-postgres pg_isready -U geno -d genonexus >/dev/null 2>&1; then
            echo "✓ PostgreSQL is ready on port $DB_PORT!"
            READY=1
            break
        fi
        sleep 1
    done
    if [ "$READY" -ne 1 ]; then
        echo "⚠️  Timed out waiting for PostgreSQL on port $DB_PORT."
        return 1
    fi

    # Check if tables need migration/initialization
    TABLE_CHECK=$($DOCKER_BIN exec genonexus-postgres psql -U geno -d genonexus -tAc "SELECT to_regclass('public.users');" 2>/dev/null || true)
    if [ "$TABLE_CHECK" != "users" ]; then
        echo "Initializing database schema from database/migrations/..."
        if [ -f "$ROOT_DIR/database/migrations/schema.sql" ]; then
            $DOCKER_BIN exec -i genonexus-postgres psql -U geno -d genonexus < "$ROOT_DIR/database/migrations/schema.sql" >/dev/null 2>&1
        fi
        for sql_file in "$ROOT_DIR"/database/migrations/*.sql; do
            [ -f "$sql_file" ] || continue
            [ "$(basename "$sql_file")" = "schema.sql" ] && continue
            $DOCKER_BIN exec -i genonexus-postgres psql -U geno -d genonexus < "$sql_file" >/dev/null 2>&1 || true
        done
        echo "✓ Database schema initialized successfully!"
    fi
}

ensure_database || true
echo ""

cleanup() {
    echo ""
    echo "Shutting down all services..."
    kill $(jobs -p) 2>/dev/null || true
    wait $(jobs -p) 2>/dev/null || true
    echo "All services stopped."
}
trap cleanup EXIT INT TERM

# 1. Genomics Engine (Port 8000)
echo "[1/3] Starting Genomics Engine on port 8000..."
(cd "$ROOT_DIR/microservices/genomics_engine" && "$PYTHON_EXEC" -m uvicorn main:app --host 127.0.0.1 --port 8000 --reload) &
GENOMICS_PID=$!
sleep 2

# 2. Epidemiology Engine (Port 8001)
echo "[2/3] Starting Epidemiology Engine on port 8001..."
(cd "$ROOT_DIR/microservices/epidemiology" && "$PYTHON_EXEC" -m uvicorn main:app --host 127.0.0.1 --port 8001 --reload) &
EPIDEMIOLOGY_PID=$!
sleep 2

# 3. Next.js Frontend (Port 3000)
echo "[3/3] Starting Next.js Frontend on port 3000..."
(cd "$ROOT_DIR" && "$ROOT_DIR/node_modules/.bin/next" dev) &
FRONTEND_PID=$!
sleep 3

echo ""
echo "============================================"
echo "  All services launched!"
echo "  Frontend:     http://localhost:3000"
echo "  Genomics:     http://localhost:8000/docs"
echo "  Epidemiology: http://localhost:8001/docs"
echo "============================================"
echo "Press Ctrl+C to stop all services."
echo ""

wait
