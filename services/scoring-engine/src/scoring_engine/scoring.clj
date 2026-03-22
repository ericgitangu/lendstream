(ns scoring-engine.scoring
  "Core credit scoring logic — deterministic scores derived from
   customer-number hashing."
  (:require [scoring-engine.db :as db]))

;; Factor weights — must sum to 1.0

(def weights
  {:payment-history    0.35
   :credit-utilization 0.30
   :account-age        0.20
   :diversity          0.15})

(defn- hash-seed
  "Derive a deterministic positive long from a customer number string."
  [customer-number]
  (Math/abs (long (hash customer-number))))

(defn- extract-factor
  "Pull a 0-100 score from specific bits of the seed.
   `shift` controls which bits we read so each factor is independent."
  [seed shift]
  (-> seed
      (bit-shift-right shift)
      (mod 101)
      int))

(defn fetch-customer-data
  "Derive deterministic factor scores from a customer number hash."
  [customer-number]
  (let [seed (hash-seed customer-number)]
    {:customer-number    customer-number
     :seed               seed
     :payment-history    (extract-factor seed 0)
     :credit-utilization (extract-factor seed 8)
     :account-age        (extract-factor seed 16)
     :diversity          (extract-factor seed 24)}))

(defn calculate-factors
  "Pipeline stage for future factor enrichment (identity for now)."
  [{:keys [payment-history credit-utilization account-age diversity]
    :as   customer-data}]
  (assoc customer-data
         :factors {:payment-history    payment-history
                   :credit-utilization credit-utilization
                   :account-age        account-age
                   :diversity          diversity}))

(defn apply-weights
  "Compute a weighted raw score (0-100) from factor scores."
  [weights {:keys [factors] :as customer-data}]
  (let [raw (->> weights
                 (map (fn [[k w]] (* (get factors k 0) w)))
                 (reduce +))]
    (assoc customer-data :raw-score raw)))

(defn clamp-score
  "Map a 0-100 raw score into the [lo, hi] credit-score range."
  [lo hi {:keys [raw-score] :as customer-data}]
  (let [scaled (* (/ raw-score 100.0) hi)
        clamped (-> scaled (max (double lo)) (min (double hi)) long)]
    (assoc customer-data :score clamped)))

(defn determine-limit
  "Derive a KES loan-limit tier from the credit score."
  [score]
  (cond
    (< score 500)  5000
    (< score 650)  15000
    (< score 750)  35000
    :else          50000))

(defn determine-exclusion
  "Scores below 350 are excluded from lending."
  [score]
  (if (< score 350)
    {:exclusion true  :exclusion-reason "Credit score too low"}
    {:exclusion false :exclusion-reason nil}))

(defn build-score-result
  "Assemble the final ScoringResult map from enriched customer data."
  [customer-number {:keys [score factors]}]
  (let [{:keys [exclusion exclusion-reason]} (determine-exclusion score)]
    {:id               (random-uuid)
     :customer-number  customer-number
     :score            score
     :limit-amount     (determine-limit score)
     :exclusion        exclusion
     :exclusion-reason exclusion-reason
     :factors          factors}))

;; Main scoring pipeline

(defn calculate-score
  "Deterministic: same customer-number always yields the same score."
  [customer-number]
  (->> customer-number
       (fetch-customer-data)
       (calculate-factors)
       (apply-weights weights)
       (clamp-score 0 850)
       (build-score-result customer-number)))

(defn calculate-score-with-history
  "Base score + historical adjustments, clamped to [0, 850]."
  [customer-number]
  (let [base-result (calculate-score customer-number)
        base-score  (:score base-result)
        adjustment  (db/get-total-adjustment customer-number)
        adjusted    (-> (+ base-score adjustment) (max 0) (min 850) long)
        {:keys [exclusion exclusion-reason]} (determine-exclusion adjusted)]
    (assoc base-result
           :base-score      base-score
           :adjustment      adjustment
           :score           adjusted
           :limit-amount    (determine-limit adjusted)
           :exclusion       exclusion
           :exclusion-reason exclusion-reason)))
