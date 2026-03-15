#!/usr/bin/env bash
set -euo pipefail

RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m'

info() { echo -e "${GREEN}[INFO]${NC} $1"; }
warn() { echo -e "${YELLOW}[WARN]${NC} $1"; }
fail() { echo -e "${RED}[FAIL]${NC} $1"; exit 1; }

echo "========================================"
echo "  NanoLend Development Setup"
echo "========================================"
echo

# Check prerequisites
info "Checking prerequisites..."

command -v docker >/dev/null 2>&1 || fail "Docker is not installed. Install from https://docker.com"
info "Docker: $(docker --version | head -1)"

command -v java >/dev/null 2>&1 || fail "Java is not installed. Install JDK 21"
JAVA_VER=$(java -version 2>&1 | head -1)
info "Java: $JAVA_VER"

command -v node >/dev/null 2>&1 || fail "Node.js is not installed. Install from https://nodejs.org"
info "Node: $(node --version)"

command -v mvn >/dev/null 2>&1 || warn "Maven not found globally (will use Docker builds)"
command -v lein >/dev/null 2>&1 || warn "Leiningen not found. Install: brew install leiningen"

# Create .env from example if it doesn't exist
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_DIR="$(dirname "$SCRIPT_DIR")"

if [ ! -f "$PROJECT_DIR/.env" ]; then
    info "Creating .env file..."
    cat > "$PROJECT_DIR/.env" << 'EOF'
# NanoLend Environment Configuration
POSTGRES_USER=nanolend
POSTGRES_PASSWORD=nanolend
POSTGRES_DB=loan_db

KAFKA_BOOTSTRAP_SERVERS=kafka:29092

REDIS_HOST=redis
REDIS_PORT=6379

JWT_SECRET=nanolend-demo-secret-key-change-in-production

SCORING_ENGINE_URL=http://scoring-engine:3000
CBS_URL=http://mock-cbs:8081
EOF
    info ".env file created"
else
    info ".env file already exists"
fi

# Pull base images
info "Pulling base Docker images..."
docker pull eclipse-temurin:21-jdk-alpine &
docker pull eclipse-temurin:21-jre-alpine &
docker pull postgres:16-alpine &
docker pull bitnami/kafka:3.7 &
docker pull redis:7-alpine &
docker pull node:20-alpine &
wait

info ""
info "========================================"
info "  Setup complete!"
info "  Run ./scripts/dev.sh to start all services"
info "========================================"
