#!/usr/bin/env bash
set -euo pipefail

GREEN='\033[0;32m'
NC='\033[0m'

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_DIR="$(dirname "$SCRIPT_DIR")"
GIT_SHA=$(git -C "$PROJECT_DIR" rev-parse --short HEAD 2>/dev/null || echo "latest")
REGISTRY=${REGISTRY:-""}

echo "========================================"
echo "  NanoLend Docker Build"
echo "  Tag: $GIT_SHA"
echo "========================================"
echo

services=(loan-service scoring-engine event-processor mock-cbs read-model-builder api-gateway)

for svc in "${services[@]}"; do
    echo -e "${GREEN}[BUILD]${NC} Building $svc:$GIT_SHA..."
    docker build -t "${REGISTRY}nanolend/$svc:$GIT_SHA" \
                 -t "${REGISTRY}nanolend/$svc:latest" \
                 "$PROJECT_DIR/services/$svc"
done

# Frontend
echo -e "${GREEN}[BUILD]${NC} Building dashboard:$GIT_SHA..."
docker build -t "${REGISTRY}nanolend/dashboard:$GIT_SHA" \
             -t "${REGISTRY}nanolend/dashboard:latest" \
             "$PROJECT_DIR/frontend/dashboard"

echo
echo -e "${GREEN}All images built successfully!${NC}"
docker images | grep nanolend
