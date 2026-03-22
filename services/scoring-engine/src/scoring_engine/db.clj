(ns scoring-engine.db
  "Database layer — HikariCP pool + next.jdbc operations.
   Side effects are isolated here; the rest of the app stays pure."
  (:require [next.jdbc :as jdbc]
            [next.jdbc.result-set :as rs]
            [mount.core :refer [defstate]]
            [taoensso.timbre :as log]
            [cheshire.core :as json])
  (:import [com.zaxxer.hikari HikariDataSource HikariConfig]))

;; ---------------------------------------------------------------------------
;; Connection pool (mount-managed lifecycle)
;; ---------------------------------------------------------------------------

(defn- make-datasource
  "Build a HikariCP DataSource from environment variables or defaults."
  []
  (let [jdbc-url  (or (System/getenv "DATABASE_URL")
                      "jdbc:postgresql://localhost:5432/scoring_db")
        user      (or (System/getenv "DATABASE_USER") "nanolend")
        password  (or (System/getenv "DATABASE_PASSWORD") "nanolend")
        config    (doto (HikariConfig.)
                   (.setJdbcUrl jdbc-url)
                   (.setUsername user)
                   (.setPassword password)
                   (.setMaximumPoolSize 5)
                   (.setMinimumIdle 1)
                   (.setConnectionTimeout 10000)
                   (.setIdleTimeout 300000)
                   (.setMaxLifetime 600000))]
    (HikariDataSource. config)))

(defstate datasource
  :start (do (log/info "Starting HikariCP connection pool")
             (make-datasource))
  :stop  (do (log/info "Stopping HikariCP connection pool")
             (.close ^HikariDataSource datasource)))

;; ---------------------------------------------------------------------------
;; Schema bootstrap
;; ---------------------------------------------------------------------------

(def ^:private create-table-ddl
  "CREATE TABLE IF NOT EXISTS scoring_history (
     id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
     token VARCHAR(255) UNIQUE NOT NULL,
     customer_number VARCHAR(50) NOT NULL,
     score INTEGER NOT NULL,
     limit_amount DECIMAL(12,2),
     exclusion BOOLEAN DEFAULT FALSE,
     exclusion_reason VARCHAR(255),
     factors JSONB,
     created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
   )")

(def ^:private create-token-index
  "CREATE INDEX IF NOT EXISTS idx_scoring_token ON scoring_history(token)")

(def ^:private create-customer-index
  "CREATE INDEX IF NOT EXISTS idx_scoring_customer ON scoring_history(customer_number)")

(def ^:private create-adjustments-table-ddl
  "CREATE TABLE IF NOT EXISTS score_adjustments (
     id SERIAL PRIMARY KEY,
     customer_number VARCHAR(50) NOT NULL,
     loan_id BIGINT NOT NULL,
     action VARCHAR(50) NOT NULL,
     adjustment INTEGER NOT NULL,
     created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
   )")

(def ^:private create-adj-customer-index
  "CREATE INDEX IF NOT EXISTS idx_adj_customer ON score_adjustments(customer_number)")

(defn ensure-schema!
  "Create the scoring_history and score_adjustments tables and indexes if they do not exist."
  []
  (try
    (jdbc/execute! datasource [create-table-ddl])
    (jdbc/execute! datasource [create-token-index])
    (jdbc/execute! datasource [create-customer-index])
    (jdbc/execute! datasource [create-adjustments-table-ddl])
    (jdbc/execute! datasource [create-adj-customer-index])
    (log/info "Database schema ensured")
    (catch Exception e
      (log/warn e "Could not ensure DB schema — will retry on first write"))))

;; ---------------------------------------------------------------------------
;; Read / Write operations
;; ---------------------------------------------------------------------------

(defn save-score-result
  "Persist a scoring result keyed by token."
  [token {:keys [customer-number score limit-amount exclusion exclusion-reason factors]}]
  (try
    (jdbc/execute-one!
     datasource
     ["INSERT INTO scoring_history (token, customer_number, score, limit_amount, exclusion, exclusion_reason, factors)
       VALUES (?, ?, ?, ?, ?, ?, ?::jsonb)"
      token
      customer-number
      score
      (bigdec limit-amount)
      exclusion
      exclusion-reason
      (json/generate-string factors)])
    (catch Exception e
      (log/error e "Failed to save score result" {:token token})
      nil)))

(defn get-score-by-token
  "Look up a scoring result by its token. Returns a kebab-case map or nil."
  [token]
  (try
    (when-let [row (jdbc/execute-one!
                    datasource
                    ["SELECT id, token, customer_number, score, limit_amount,
                             exclusion, exclusion_reason, factors, created_at
                      FROM scoring_history
                      WHERE token = ?"
                     token]
                    {:builder-fn rs/as-unqualified-kebab-maps})]
      (-> row
          (update :factors #(when % (json/parse-string % true)))
          (update :limit-amount #(when % (long %)))))
    (catch Exception e
      (log/error e "Failed to fetch score by token" {:token token})
      nil)))

;; ---------------------------------------------------------------------------
;; Score adjustments
;; ---------------------------------------------------------------------------

(defn save-score-adjustment
  "Record a score adjustment. Each repayment/event creates a separate row
   so that multiple repayments on the same loan each contribute to the score."
  [customer-number loan-id action adjustment]
  (try
    (jdbc/execute-one!
     datasource
     ["INSERT INTO score_adjustments (customer_number, loan_id, action, adjustment)
       VALUES (?, ?, ?, ?)"
      customer-number
      loan-id
      action
      adjustment])
    (catch Exception e
      (log/error e "Failed to save score adjustment"
                 {:customer-number customer-number :loan-id loan-id :action action})
      nil)))

(defn get-total-adjustment
  "Return the SUM of all adjustments for a customer, or 0 if none exist."
  [customer-number]
  (try
    (let [row (jdbc/execute-one!
               datasource
               ["SELECT COALESCE(SUM(adjustment), 0) AS total
                 FROM score_adjustments
                 WHERE customer_number = ?"
                customer-number]
               {:builder-fn rs/as-unqualified-kebab-maps})]
      (long (:total row)))
    (catch Exception e
      (log/error e "Failed to fetch total adjustment" {:customer-number customer-number})
      0)))
