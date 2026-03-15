locals {
  secret_ref = {
    for key, _ in local.secrets :
    key => google_secret_manager_secret.secrets[key].id
  }
  image_base = "${var.region}-docker.pkg.dev/${var.project_id}/nanolend"
}

# --- loan-service ---
resource "google_cloud_run_v2_service" "loan_service" {
  name     = "nanolend-loan-service"
  location = var.region

  template {
    service_account = google_service_account.cloud_run.email

    scaling {
      min_instance_count = 0
      max_instance_count = 10
    }

    timeout = "300s"

    containers {
      image = "${local.image_base}/loan-service:v4"

      ports {
        container_port = 8080
      }

      resources {
        limits = {
          memory = "512Mi"
          cpu    = "1"
        }
      }

      startup_probe {
        tcp_socket {
          port = 8080
        }
        initial_delay_seconds = 10
        period_seconds        = 5
        failure_threshold     = 12
        timeout_seconds       = 3
      }

      env {
        name  = "SPRING_PROFILES_ACTIVE"
        value = "cloud"
      }

      env {
        name  = "JAVA_TOOL_OPTIONS"
        value = "-XX:+TieredCompilation -XX:TieredStopAtLevel=1"
      }

      env {
        name = "NEON_LOAN_DB_URL"
        value_source {
          secret_key_ref {
            secret  = local.secret_ref["neon-loan-db-url"]
            version = "latest"
          }
        }
      }

      env {
        name = "NEON_DB_USER"
        value_source {
          secret_key_ref {
            secret  = local.secret_ref["neon-db-user"]
            version = "latest"
          }
        }
      }

      env {
        name = "NEON_DB_PASSWORD"
        value_source {
          secret_key_ref {
            secret  = local.secret_ref["neon-db-password"]
            version = "latest"
          }
        }
      }

      env {
        name = "JWT_SECRET"
        value_source {
          secret_key_ref {
            secret  = local.secret_ref["jwt-secret"]
            version = "latest"
          }
        }
      }

      env {
        name = "QSTASH_URL"
        value_source {
          secret_key_ref {
            secret  = local.secret_ref["qstash-url"]
            version = "latest"
          }
        }
      }

      env {
        name = "QSTASH_TOKEN"
        value_source {
          secret_key_ref {
            secret  = local.secret_ref["qstash-token"]
            version = "latest"
          }
        }
      }

      env {
        name  = "SCORING_ENGINE_URL"
        value = google_cloud_run_v2_service.scoring_engine.uri
      }

      env {
        name  = "CBS_URL"
        value = google_cloud_run_v2_service.mock_cbs.uri
      }

      env {
        name  = "EVENT_PROCESSOR_URL"
        value = google_cloud_run_v2_service.event_processor.uri
      }

      env {
        name  = "READ_MODEL_BUILDER_URL"
        value = google_cloud_run_v2_service.read_model_builder.uri
      }
    }
  }

  depends_on = [google_secret_manager_secret_version.secrets]
}

# --- scoring-engine (Clojure) ---
resource "google_cloud_run_v2_service" "scoring_engine" {
  name     = "nanolend-scoring-engine"
  location = var.region

  template {
    service_account = google_service_account.cloud_run.email

    scaling {
      min_instance_count = 0
      max_instance_count = 10
    }

    containers {
      image = "${local.image_base}/scoring-engine:latest"

      ports {
        container_port = 3000
      }

      resources {
        limits = {
          memory = "512Mi"
          cpu    = "1"
        }
      }

      env {
        name = "DATABASE_URL"
        value_source {
          secret_key_ref {
            secret  = local.secret_ref["neon-scoring-db-url"]
            version = "latest"
          }
        }
      }

      env {
        name = "DATABASE_USER"
        value_source {
          secret_key_ref {
            secret  = local.secret_ref["neon-db-user"]
            version = "latest"
          }
        }
      }

      env {
        name = "DATABASE_PASSWORD"
        value_source {
          secret_key_ref {
            secret  = local.secret_ref["neon-db-password"]
            version = "latest"
          }
        }
      }
    }
  }

  depends_on = [google_secret_manager_secret_version.secrets]
}

# --- event-processor ---
resource "google_cloud_run_v2_service" "event_processor" {
  name     = "nanolend-event-processor"
  location = var.region

  template {
    service_account = google_service_account.cloud_run.email

    scaling {
      min_instance_count = 0
      max_instance_count = 10
    }

    containers {
      image = "${local.image_base}/event-processor:latest"

      ports {
        container_port = 8083
      }

      resources {
        limits = {
          memory = "512Mi"
          cpu    = "1"
        }
      }

      env {
        name  = "SPRING_PROFILES_ACTIVE"
        value = "cloud"
      }

      env {
        name  = "JAVA_TOOL_OPTIONS"
        value = "-XX:+TieredCompilation -XX:TieredStopAtLevel=1"
      }

      env {
        name = "NEON_LOAN_DB_URL"
        value_source {
          secret_key_ref {
            secret  = local.secret_ref["neon-loan-db-url"]
            version = "latest"
          }
        }
      }

      env {
        name = "NEON_DB_USER"
        value_source {
          secret_key_ref {
            secret  = local.secret_ref["neon-db-user"]
            version = "latest"
          }
        }
      }

      env {
        name = "NEON_DB_PASSWORD"
        value_source {
          secret_key_ref {
            secret  = local.secret_ref["neon-db-password"]
            version = "latest"
          }
        }
      }

      env {
        name = "UPSTASH_REDIS_URL"
        value_source {
          secret_key_ref {
            secret  = local.secret_ref["upstash-redis-url"]
            version = "latest"
          }
        }
      }

      env {
        name = "QSTASH_CURRENT_SIGNING_KEY"
        value_source {
          secret_key_ref {
            secret  = local.secret_ref["qstash-signing-key"]
            version = "latest"
          }
        }
      }
    }
  }

  depends_on = [google_secret_manager_secret_version.secrets]
}

# --- mock-cbs ---
resource "google_cloud_run_v2_service" "mock_cbs" {
  name     = "nanolend-mock-cbs"
  location = var.region

  template {
    service_account = google_service_account.cloud_run.email

    scaling {
      min_instance_count = 0
      max_instance_count = 10
    }

    containers {
      image = "${local.image_base}/mock-cbs:latest"

      ports {
        container_port = 8081
      }

      resources {
        limits = {
          memory = "512Mi"
          cpu    = "1"
        }
      }

      env {
        name  = "SPRING_PROFILES_ACTIVE"
        value = "cloud"
      }

      env {
        name  = "JAVA_TOOL_OPTIONS"
        value = "-XX:+TieredCompilation -XX:TieredStopAtLevel=1"
      }
    }
  }
}

# --- read-model-builder ---
resource "google_cloud_run_v2_service" "read_model_builder" {
  name     = "nanolend-read-model-builder"
  location = var.region

  template {
    service_account = google_service_account.cloud_run.email

    scaling {
      min_instance_count = 0
      max_instance_count = 10
    }

    containers {
      image = "${local.image_base}/read-model-builder:latest"

      ports {
        container_port = 8084
      }

      resources {
        limits = {
          memory = "512Mi"
          cpu    = "1"
        }
      }

      env {
        name  = "SPRING_PROFILES_ACTIVE"
        value = "cloud"
      }

      env {
        name  = "JAVA_TOOL_OPTIONS"
        value = "-XX:+TieredCompilation -XX:TieredStopAtLevel=1"
      }

      env {
        name = "NEON_ANALYTICS_DB_URL"
        value_source {
          secret_key_ref {
            secret  = local.secret_ref["neon-analytics-db-url"]
            version = "latest"
          }
        }
      }

      env {
        name = "NEON_DB_USER"
        value_source {
          secret_key_ref {
            secret  = local.secret_ref["neon-db-user"]
            version = "latest"
          }
        }
      }

      env {
        name = "NEON_DB_PASSWORD"
        value_source {
          secret_key_ref {
            secret  = local.secret_ref["neon-db-password"]
            version = "latest"
          }
        }
      }

      env {
        name = "QSTASH_CURRENT_SIGNING_KEY"
        value_source {
          secret_key_ref {
            secret  = local.secret_ref["qstash-signing-key"]
            version = "latest"
          }
        }
      }
    }
  }

  depends_on = [google_secret_manager_secret_version.secrets]
}

# --- api-gateway ---
resource "google_cloud_run_v2_service" "api_gateway" {
  name     = "nanolend-api-gateway"
  location = var.region

  template {
    service_account = google_service_account.cloud_run.email

    scaling {
      min_instance_count = 0
      max_instance_count = 10
    }

    containers {
      image = "${local.image_base}/api-gateway:latest"

      ports {
        container_port = 8085
      }

      resources {
        limits = {
          memory = "512Mi"
          cpu    = "1"
        }
      }

      env {
        name  = "SPRING_PROFILES_ACTIVE"
        value = "cloud"
      }

      env {
        name  = "JAVA_TOOL_OPTIONS"
        value = "-XX:+TieredCompilation -XX:TieredStopAtLevel=1"
      }

      env {
        name = "UPSTASH_REDIS_URL"
        value_source {
          secret_key_ref {
            secret  = local.secret_ref["upstash-redis-url"]
            version = "latest"
          }
        }
      }

      env {
        name = "JWT_SECRET"
        value_source {
          secret_key_ref {
            secret  = local.secret_ref["jwt-secret"]
            version = "latest"
          }
        }
      }

      env {
        name  = "LOAN_SERVICE_URL"
        value = google_cloud_run_v2_service.loan_service.uri
      }

      env {
        name  = "SCORING_ENGINE_URL"
        value = google_cloud_run_v2_service.scoring_engine.uri
      }

      env {
        name  = "ANALYTICS_URL"
        value = google_cloud_run_v2_service.read_model_builder.uri
      }

      env {
        name  = "VERCEL_DOMAIN"
        value = var.vercel_domain
      }
    }
  }

  depends_on = [google_secret_manager_secret_version.secrets]
}

# Make all services publicly accessible
locals {
  all_services = {
    loan-service       = google_cloud_run_v2_service.loan_service
    scoring-engine     = google_cloud_run_v2_service.scoring_engine
    event-processor    = google_cloud_run_v2_service.event_processor
    mock-cbs           = google_cloud_run_v2_service.mock_cbs
    read-model-builder = google_cloud_run_v2_service.read_model_builder
    api-gateway        = google_cloud_run_v2_service.api_gateway
  }
}

resource "google_cloud_run_v2_service_iam_member" "public" {
  for_each = local.all_services

  project  = var.project_id
  location = var.region
  name     = each.value.name
  role     = "roles/run.invoker"
  member   = "allUsers"
}
