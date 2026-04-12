(ns scoring-engine.handlers-test
  (:require [clojure.test :refer [deftest testing is use-fixtures]]
            [ring.mock.request :as mock]
            [cheshire.core :as json]
            [scoring-engine.routes :as routes]
            [scoring-engine.cache :as cache]))

;; ---------------------------------------------------------------------------
;; We test handlers through the full Ring stack (routes/app) but without
;; a database — the cache layer is sufficient for handler-level tests.
;; ---------------------------------------------------------------------------

(def app (routes/app))

(use-fixtures :each
  (fn [f]
    (cache/cache-clear!)
    (f)))

(defn- json-body
  "Parse a Ring response body (string or InputStream) as JSON."
  [response]
  (let [b (:body response)]
    (cond
      (string? b)                    (json/parse-string b true)
      (instance? java.io.InputStream b) (json/parse-stream (clojure.java.io/reader b) true)
      (map? b)                       b
      :else                          (json/parse-string (str b) true))))

;; ---------------------------------------------------------------------------
;; Health
;; ---------------------------------------------------------------------------

(deftest health-endpoint
  (testing "GET /api/v1/score/health returns UP"
    (let [response (app (mock/request :get "/api/v1/score/health"))
          body     (json-body response)]
      (is (= 200 (:status response)))
      (is (= "UP" (:status body)))
      (is (= "scoring-engine" (:service body))))))

;; ---------------------------------------------------------------------------
;; Initiate
;; ---------------------------------------------------------------------------

(deftest initiate-score-returns-token
  (testing "POST /api/v1/score/initiate with valid customerNumber"
    (let [response (app (-> (mock/request :post "/api/v1/score/initiate")
                            (mock/content-type "application/json")
                            (mock/body (json/generate-string {:customerNumber "KE001"}))))
          body     (json-body response)]
      (is (= 200 (:status response)))
      (is (string? (:token body)))
      (is (= "INITIATED" (:status body)))
      (is (= "KE001" (:customerNumber body))))))

(deftest initiate-score-missing-customer
  (testing "POST /api/v1/score/initiate without customerNumber returns 400"
    (let [response (app (-> (mock/request :post "/api/v1/score/initiate")
                            (mock/content-type "application/json")
                            (mock/body (json/generate-string {}))))
          body     (json-body response)]
      (is (= 400 (:status response)))
      (is (some? (get-in body [:error :message]))))))

;; ---------------------------------------------------------------------------
;; Retrieve score
;; ---------------------------------------------------------------------------

(deftest get-score-after-initiate
  (testing "GET /api/v1/score/:token returns the cached score"
    ;; First initiate to populate the cache
    (let [init-resp (app (-> (mock/request :post "/api/v1/score/initiate")
                             (mock/content-type "application/json")
                             (mock/body (json/generate-string {:customerNumber "KE002"}))))
          init-body (json-body init-resp)
          token     (:token init-body)
          ;; Now retrieve
          get-resp  (app (mock/request :get (str "/api/v1/score/" token)))
          get-body  (json-body get-resp)]
      (is (= 200 (:status get-resp)))
      (is (= "KE002" (:customerNumber get-body)))
      (is (integer? (:score get-body)))
      (is (<= 300 (:score get-body) 850))
      (is (number? (:limitAmount get-body)))
      (is (boolean? (:exclusion get-body))))))

(deftest get-score-not-found
  (testing "GET /api/v1/score/nonexistent returns 404"
    (let [response (app (mock/request :get "/api/v1/score/nonexistent"))
          body     (json-body response)]
      (is (= 404 (:status response)))
      (is (= "nonexistent" (:token body))))))
