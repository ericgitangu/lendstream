terraform {
  required_version = ">= 1.5"

  required_providers {
    google = {
      source  = "hashicorp/google"
      version = "~> 5.0"
    }
  }
}

provider "google" {
  project = var.project_id
  region  = var.region
}

# Artifact Registry for Docker images
resource "google_artifact_registry_repository" "nanolend" {
  location      = var.region
  repository_id = "nanolend"
  format        = "DOCKER"
  description   = "NanoLend Docker images"
}

# Secret Manager secrets for SaaS credentials
locals {
  secrets = {
    neon-loan-db-url      = var.neon_loan_db_url
    neon-analytics-db-url = var.neon_analytics_db_url
    neon-scoring-db-url   = var.neon_scoring_db_url
    neon-db-user          = var.neon_db_user
    neon-db-password      = var.neon_db_password
    upstash-redis-url     = var.upstash_redis_url
    jwt-secret            = var.jwt_secret
    qstash-url            = var.qstash_url
    qstash-token          = var.qstash_token
    qstash-signing-key    = var.qstash_signing_key
  }
}

resource "google_secret_manager_secret" "secrets" {
  for_each  = local.secrets
  secret_id = "nanolend-${each.key}"

  replication {
    auto {}
  }
}

resource "google_secret_manager_secret_version" "secrets" {
  for_each    = local.secrets
  secret      = google_secret_manager_secret.secrets[each.key].id
  secret_data = each.value
}

# Service account for Cloud Run to access secrets
resource "google_service_account" "cloud_run" {
  account_id   = "nanolend-cloud-run"
  display_name = "NanoLend Cloud Run Service Account"
}

resource "google_secret_manager_secret_iam_member" "cloud_run_access" {
  for_each  = local.secrets
  secret_id = google_secret_manager_secret.secrets[each.key].id
  role      = "roles/secretmanager.secretAccessor"
  member    = "serviceAccount:${google_service_account.cloud_run.email}"
}
