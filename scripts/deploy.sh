#!/usr/bin/env bash
set -euo pipefail

GREEN='\033[0;32m'
RED='\033[0;31m'
NC='\033[0m'

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_DIR="$(dirname "$SCRIPT_DIR")"
TERRAFORM_DIR="$PROJECT_DIR/infrastructure/terraform"

GIT_SHA=$(git -C "$PROJECT_DIR" rev-parse --short HEAD 2>/dev/null || echo "latest")
PROJECT_ID=${GCP_PROJECT_ID:?"Set GCP_PROJECT_ID environment variable"}
REGION=${GCP_REGION:-"africa-south1"}
REGISTRY="$REGION-docker.pkg.dev/$PROJECT_ID/nanolend"

echo "========================================"
echo "  NanoLend Deploy to GCP"
echo "  Project: $PROJECT_ID"
echo "  Region:  $REGION"
echo "  Tag:     $GIT_SHA"
echo "========================================"
echo

# Build and push images
echo -e "${GREEN}[DEPLOY]${NC} Building and pushing images..."
REGISTRY="$REGISTRY/" "$SCRIPT_DIR/build.sh"

services=(loan-service scoring-engine event-processor mock-cbs read-model-builder api-gateway dashboard)
for svc in "${services[@]}"; do
    echo -e "${GREEN}[PUSH]${NC} Pushing $svc..."
    docker push "$REGISTRY/$svc:$GIT_SHA"
    docker push "$REGISTRY/$svc:latest"
done

# Terraform apply
echo -e "${GREEN}[DEPLOY]${NC} Applying Terraform..."
cd "$TERRAFORM_DIR"
terraform init
terraform plan -var="project_id=$PROJECT_ID" -var="region=$REGION"
echo
echo -e "${RED}Review the plan above. Apply? (yes/no)${NC}"
read -r CONFIRM
if [ "$CONFIRM" = "yes" ]; then
    terraform apply -var="project_id=$PROJECT_ID" -var="region=$REGION" -auto-approve
    echo
    terraform output service_urls
else
    echo "Deploy cancelled."
fi
