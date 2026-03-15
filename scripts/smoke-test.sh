#!/usr/bin/env bash
set -euo pipefail

RED='\033[0;31m'
GREEN='\033[0;32m'
NC='\033[0m'
FAILED=0

check() {
    local name=$1
    local url=$2
    local expected=${3:-200}

    STATUS=$(curl -sf -o /dev/null -w "%{http_code}" "$url" 2>/dev/null || echo "000")
    if [ "$STATUS" = "$expected" ]; then
        echo -e "  ${GREEN}✓${NC} $name ($STATUS)"
    else
        echo -e "  ${RED}✗${NC} $name (got $STATUS, expected $expected)"
        FAILED=$((FAILED + 1))
    fi
}

echo "========================================"
echo "  NanoLend Smoke Tests"
echo "========================================"
echo

echo "Health Checks:"
check "Loan Service Health" "http://localhost:8080/actuator/health"
check "Scoring Engine Health" "http://localhost:3000/api/v1/score/health"
check "Mock CBS Health" "http://localhost:8081/actuator/health"
check "Event Processor Health" "http://localhost:8083/actuator/health"
check "Read Model Builder Health" "http://localhost:8084/actuator/health"
check "API Gateway Health" "http://localhost:8085/actuator/health"

echo
echo "API Endpoints:"
check "Swagger UI" "http://localhost:8080/swagger-ui.html" "302"
check "Loans API" "http://localhost:8080/api/v1/loans?customerNumber=KE001"
check "Score Health via Gateway" "http://localhost:8085/api/v1/score/health"
check "Analytics Loans" "http://localhost:8084/api/v1/analytics/loans"
check "Analytics Stats" "http://localhost:8084/api/v1/analytics/stats/daily"

echo
echo "Observability:"
check "Prometheus" "http://localhost:9090/-/healthy"
check "Grafana" "http://localhost:3001/api/health"
check "Kibana" "http://localhost:5601/api/status"
check "Prometheus Metrics (loan-service)" "http://localhost:8080/actuator/prometheus"

echo
echo "Circuit Breaker:"
check "Circuit Breaker State" "http://localhost:8080/actuator/circuitbreakers"

echo
echo "========================================"
if [ $FAILED -eq 0 ]; then
    echo -e "${GREEN}All smoke tests passed!${NC}"
else
    echo -e "${RED}$FAILED test(s) failed${NC}"
    exit 1
fi
