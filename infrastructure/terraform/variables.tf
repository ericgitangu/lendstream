variable "project_id" {
  description = "GCP project ID"
  type        = string
}

variable "region" {
  description = "GCP region"
  type        = string
  default     = "africa-south1"
}

# Neon Postgres
variable "neon_loan_db_url" {
  description = "Neon pooled JDBC URL for loan_db"
  type        = string
  sensitive   = true
}

variable "neon_scoring_db_url" {
  description = "Neon JDBC URL for scoring_db (used by scoring-engine DATABASE_URL)"
  type        = string
  sensitive   = true
}

variable "neon_analytics_db_url" {
  description = "Neon pooled JDBC URL for analytics_db"
  type        = string
  sensitive   = true
}

variable "neon_db_user" {
  description = "Neon database username"
  type        = string
  sensitive   = true
}

variable "neon_db_password" {
  description = "Neon database password"
  type        = string
  sensitive   = true
}

# Upstash Redis
variable "upstash_redis_url" {
  description = "Upstash Redis TLS URL (rediss://...)"
  type        = string
  sensitive   = true
}

# QStash
variable "qstash_url" {
  description = "QStash base URL (e.g. https://qstash-eu-central-1.upstash.io)"
  type        = string
  sensitive   = true
}

variable "qstash_token" {
  description = "QStash bearer token for publishing events"
  type        = string
  sensitive   = true
}

variable "qstash_signing_key" {
  description = "QStash current signing key for verifying HTTP push signatures"
  type        = string
  sensitive   = true
}

# JWT
variable "jwt_secret" {
  description = "JWT signing secret"
  type        = string
  sensitive   = true
}

# Vercel
variable "vercel_domain" {
  description = "Vercel frontend domain"
  type        = string
  default     = "https://nanolend-app.vercel.app"
}
