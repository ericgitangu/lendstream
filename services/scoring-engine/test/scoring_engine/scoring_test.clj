(ns scoring-engine.scoring-test
  (:require [clojure.test :refer [deftest testing is are]]
            [scoring-engine.scoring :as scoring]))

(deftest factor-weights-sum-to-one
  (testing "All factor weights must sum to exactly 1.0"
    (is (== 1.0 (reduce + (vals scoring/weights))))))

(deftest calculate-score-returns-valid-range
  (testing "Score is always between 300 and 850 inclusive"
    (doseq [cn ["KE001" "KE002" "KE999" "EDGE" "" "a" "ZZ-LONG-CUSTOMER-ID-12345"]]
      (let [{:keys [score]} (scoring/calculate-score cn)]
        (is (<= 300 score 850)
            (str "Score " score " out of range for customer " cn))))))

(deftest deterministic-scoring
  (testing "Same customer number always yields the same score"
    (let [r1 (scoring/calculate-score "KE001")
          r2 (scoring/calculate-score "KE001")]
      (is (= (:score r1) (:score r2)))
      (is (= (:limit-amount r1) (:limit-amount r2)))
      (is (= (:exclusion r1) (:exclusion r2)))
      (is (= (:factors r1) (:factors r2))))))

(deftest different-customers-differ
  (testing "Different customer numbers produce different scores (probabilistically)"
    ;; With 50 distinct inputs, the chance of all colliding is negligible.
    (let [scores (->> (range 50)
                      (map #(str "CUST-" %))
                      (map scoring/calculate-score)
                      (map :score)
                      set)]
      (is (> (count scores) 1)
          "Expected more than one unique score across 50 customers"))))

(deftest exclusion-logic
  (testing "Scores below 350 are excluded"
    (is (true?  (:exclusion (scoring/determine-exclusion 300))))
    (is (true?  (:exclusion (scoring/determine-exclusion 349))))
    (is (= "Credit score too low" (:exclusion-reason (scoring/determine-exclusion 300)))))
  (testing "Scores at or above 350 are not excluded"
    (is (false? (:exclusion (scoring/determine-exclusion 350))))
    (is (false? (:exclusion (scoring/determine-exclusion 850))))
    (is (nil?   (:exclusion-reason (scoring/determine-exclusion 500))))))

(deftest limit-amount-tiers
  (testing "Limit amounts follow the defined tiers"
    (are [score expected-limit]
      (= expected-limit (scoring/determine-limit score))
      300  5000
      499  5000
      500  15000
      649  15000
      650  35000
      749  35000
      750  50000
      850  50000)))

(deftest score-result-structure
  (testing "calculate-score returns a well-formed result map"
    (let [result (scoring/calculate-score "KE001")]
      (is (uuid? (:id result)))
      (is (= "KE001" (:customer-number result)))
      (is (integer? (:score result)))
      (is (number? (:limit-amount result)))
      (is (boolean? (:exclusion result)))
      (is (map? (:factors result)))
      (is (contains? (:factors result) :payment-history))
      (is (contains? (:factors result) :credit-utilization))
      (is (contains? (:factors result) :account-age))
      (is (contains? (:factors result) :diversity)))))
