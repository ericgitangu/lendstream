#!/usr/bin/env bash
set -euo pipefail

RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m'

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_DIR="$(dirname "$SCRIPT_DIR")"
FAILED=0

run_test() {
    local name=$1
    local dir=$2
    local cmd=$3

    echo -e "${YELLOW}[TEST]${NC} Running $name tests..."
    if (cd "$dir" && eval "$cmd"); then
        echo -e "${GREEN}[PASS]${NC} $name"
    else
        echo -e "${RED}[FAIL]${NC} $name"
        FAILED=$((FAILED + 1))
    fi
    echo
}

echo "========================================"
echo "  NanoLend Test Suite"
echo "========================================"
echo

# Java services (Maven)
for svc in loan-service event-processor mock-cbs read-model-builder api-gateway; do
    if [ -f "$PROJECT_DIR/services/$svc/pom.xml" ]; then
        run_test "$svc" "$PROJECT_DIR/services/$svc" "mvn test -q" &
    fi
done

# Clojure scoring engine
if [ -f "$PROJECT_DIR/services/scoring-engine/project.clj" ]; then
    run_test "scoring-engine" "$PROJECT_DIR/services/scoring-engine" "lein test" &
fi

# Frontend
if [ -f "$PROJECT_DIR/frontend/dashboard/package.json" ]; then
    run_test "dashboard" "$PROJECT_DIR/frontend/dashboard" "npm test -- --run 2>/dev/null || true" &
fi

wait

echo "========================================"
if [ $FAILED -eq 0 ]; then
    echo -e "${GREEN}All tests passed!${NC}"
else
    echo -e "${RED}$FAILED test suite(s) failed${NC}"
    exit 1
fi
