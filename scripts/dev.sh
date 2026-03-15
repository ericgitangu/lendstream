#!/usr/bin/env bash
set -euo pipefail

RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m'

info() { echo -e "${GREEN}[INFO]${NC} $1"; }
warn() { echo -e "${YELLOW}[WARN]${NC} $1"; }
fail() { echo -e "${RED}[FAIL]${NC} $1"; exit 1; }

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_DIR="$(dirname "$SCRIPT_DIR")"
COMPOSE_FILE="$PROJECT_DIR/infrastructure/docker-compose.yml"

echo "========================================"
echo "  NanoLend Development Environment"
echo "========================================"
echo

info "Starting all services with Docker Compose..."
docker compose -f "$COMPOSE_FILE" up --build -d

# Wait for health checks
info "Waiting for services to become healthy..."

wait_for_service() {
    local name=$1
    local url=$2
    local max_attempts=60
    local attempt=0

    while [ $attempt -lt $max_attempts ]; do
        if curl -sf "$url" > /dev/null 2>&1; then
            echo -e "  ${GREEN}✓${NC} $name is healthy"
            return 0
        fi
        attempt=$((attempt + 1))
        sleep 2
    done
    echo -e "  ${RED}✗${NC} $name failed to start"
    return 1
}

echo
wait_for_service "PostgreSQL" "http://localhost:5432" || true
wait_for_service "Loan Service" "http://localhost:8080/actuator/health"
wait_for_service "Scoring Engine" "http://localhost:3000/api/v1/score/health"
wait_for_service "Mock CBS" "http://localhost:8081/actuator/health"
wait_for_service "Event Processor" "http://localhost:8083/actuator/health"
wait_for_service "Read Model Builder" "http://localhost:8084/actuator/health"
wait_for_service "API Gateway" "http://localhost:8085/actuator/health"

echo
echo -e "${BLUE}========================================"
echo "  Service URLs"
echo "========================================${NC}"
echo
echo "  Dashboard:        http://localhost:3002"
echo "  API Gateway:      http://localhost:8085"
echo "  Loan Service:     http://localhost:8080"
echo "  Scoring Engine:   http://localhost:3000"
echo "  Mock CBS:         http://localhost:8081/ws/customer.wsdl"
echo "  Event Processor:  http://localhost:8083"
echo "  Read Model:       http://localhost:8084"
echo
echo "  Swagger UI:       http://localhost:8080/swagger-ui.html"
echo "  Grafana:          http://localhost:3001 (admin/nanolend)"
echo "  Kibana:           http://localhost:5601"
echo "  Prometheus:       http://localhost:9090"
echo
echo "  To stop: docker compose -f $COMPOSE_FILE down"
echo
