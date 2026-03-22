(ns scoring-engine.handlers
  "HTTP request handlers — thin glue between Ring requests and domain logic.
   Heavy use of destructuring to keep handler bodies readable."
  (:require [scoring-engine.scoring :as scoring]
            [scoring-engine.cache :as cache]
            [scoring-engine.db :as db]
            [taoensso.timbre :as log]))

;; ---------------------------------------------------------------------------
;; POST /api/v1/score/initiate
;; ---------------------------------------------------------------------------

(defn initiate-score
  "Accept a customerNumber, run the scoring pipeline, cache + persist the
   result, and return a token the client uses to retrieve the score."
  [{:keys [body]}]
  (let [{:strs [customerNumber]} body]
    (if (or (nil? customerNumber) (empty? customerNumber))
      {:status 400
       :body   {:error {:code    "INVALID_REQUEST"
                        :message "customerNumber is required"}}}
      (let [token  (str (random-uuid))
            result (scoring/calculate-score-with-history customerNumber)]
        (log/info "Score initiated" {:customer-number customerNumber
                                     :token           token
                                     :score           (:score result)})
        (cache/cache-put! token result)
        (future (db/save-score-result token result))
        {:status 200
         :body   {:token          token
                  :status         "INITIATED"
                  :customerNumber customerNumber}}))))

;; ---------------------------------------------------------------------------
;; GET /api/v1/score/:token
;; ---------------------------------------------------------------------------

(defn get-score
  "Retrieve a previously computed scoring result by its token.
   Checks the in-memory cache first, falls back to the database."
  [{{:keys [token]} :path-params}]
  (if-let [result (or (cache/cache-get token)
                      (db/get-score-by-token token))]
    {:status 200
     :body   {:id              (str (:id result))
              :customerNumber  (:customer-number result)
              :score           (:score result)
              :limitAmount     (:limit-amount result)
              :exclusion       (:exclusion result)
              :exclusionReason (:exclusion-reason result)}}
    {:status 404
     :body   {:error {:code    "NOT_FOUND"
                      :message "Score not found"}
              :token token}}))

;; ---------------------------------------------------------------------------
;; GET /api/v1/score/health
;; ---------------------------------------------------------------------------

(defn health
  "Simple liveness probe."
  [_request]
  {:status 200
   :body   {:status  "UP"
            :service "scoring-engine"}})

;; ---------------------------------------------------------------------------
;; POST /api/v1/score/adjust
;; ---------------------------------------------------------------------------

(defn adjust-score
  "Record a score adjustment for a customer+loan+action combination.
   Called by the loan-service when a loan event occurs (repayment, completion, etc.)."
  [{:keys [body]}]
  (let [{:strs [customerNumber loanId action adjustment]} body]
    (if (or (nil? customerNumber) (nil? loanId) (nil? action) (nil? adjustment))
      {:status 400
       :body   {:error {:code    "INVALID_REQUEST"
                        :message "customerNumber, loanId, action, and adjustment are required"}}}
      (do
        (log/info "Recording score adjustment"
                  {:customer-number customerNumber
                   :loan-id         loanId
                   :action          action
                   :adjustment      adjustment})
        (db/save-score-adjustment customerNumber loanId action adjustment)
        {:status 200
         :body   {:status         "ACCEPTED"
                  :customerNumber customerNumber
                  :loanId         loanId
                  :action         action
                  :adjustment     adjustment}}))))
