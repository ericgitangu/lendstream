(ns scoring-engine.middleware
  "Ring middleware: correlation IDs, error handling, basic metrics."
  (:require [taoensso.timbre :as log]
            [cheshire.core :as json]))

;; ---------------------------------------------------------------------------
;; Correlation ID
;; ---------------------------------------------------------------------------

(defn wrap-correlation-id
  "Reads X-Correlation-ID from the request or generates a UUID.
   Attaches it to both the request map and the response headers."
  [handler]
  (fn [request]
    (let [corr-id (or (get-in request [:headers "x-correlation-id"])
                      (str (random-uuid)))
          request (assoc request :correlation-id corr-id)
          response (handler request)]
      (assoc-in response [:headers "X-Correlation-ID"] corr-id))))

;; ---------------------------------------------------------------------------
;; Metrics (simple atoms — Prometheus counters wired separately if needed)
;; ---------------------------------------------------------------------------

(def request-count (atom 0))
(def request-latency-sum (atom 0))

(defn wrap-metrics
  "Increment request counter and accumulate latency in milliseconds."
  [handler]
  (fn [request]
    (let [start    (System/nanoTime)
          response (handler request)
          elapsed  (/ (- (System/nanoTime) start) 1e6)]
      (swap! request-count inc)
      (swap! request-latency-sum + (long elapsed))
      response)))

;; ---------------------------------------------------------------------------
;; Error handling
;; ---------------------------------------------------------------------------

(defn wrap-error-handling
  "Catch unhandled exceptions and return a structured JSON error response."
  [handler]
  (fn [request]
    (try
      (handler request)
      (catch Exception e
        (log/error e "Unhandled exception" {:uri (:uri request)})
        {:status 500
         :headers {"Content-Type" "application/json"}
         :body (json/generate-string
                {:error {:code    "INTERNAL_ERROR"
                         :message "An unexpected error occurred"}})}))))
