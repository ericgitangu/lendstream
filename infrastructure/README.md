# Infrastructure

## Local (Docker Compose)
15 containers: 7 application services + 8 infrastructure (PostgreSQL, Kafka, Redis, Prometheus, Grafana, Elasticsearch, Logstash, Kibana).

```bash
docker compose up --build -d
```

Full observability stack runs locally — Grafana dashboards are pre-provisioned, Prometheus scrape configs are included, ELK pipeline is wired.

## Cloud (GCP Cloud Run + Vercel)
Terraform manages 6 Cloud Run services, Secret Manager, Artifact Registry, and IAM bindings. Frontend deploys to Vercel.

```bash
cd terraform && terraform init && terraform apply
```

The cloud deployment intentionally drops the observability stack. Prometheus + Grafana + ELK on Cloud Run would cost more than the application services — defeating the scale-to-zero cost model. Actuator metrics endpoints remain exposed for ad-hoc scraping.

## Kubernetes
K8s manifests in `k8s/` for environments where managed Kafka and dedicated compute are available.
