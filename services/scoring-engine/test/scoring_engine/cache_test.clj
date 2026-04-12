(ns scoring-engine.cache-test
  (:require [clojure.test :refer [deftest testing is use-fixtures]]
            [scoring-engine.cache :as cache]))

;; Reset the cache atom before every test
(use-fixtures :each
  (fn [f]
    (cache/cache-clear!)
    (f)))

(deftest cache-put-and-get
  (testing "Storing a result and retrieving it returns the same data"
    (let [token  "tok-123"
          result {:score 720 :customer-number "KE001"}]
      (cache/cache-put! token result)
      (is (= result (cache/cache-get token))))))

(deftest cache-miss-returns-nil
  (testing "Looking up a nonexistent token returns nil"
    (is (nil? (cache/cache-get "nonexistent")))))

(deftest cache-ttl-eviction
  (testing "Entries older than TTL are evicted and return nil on get"
    (let [token "tok-old"
          result {:score 500}]
      ;; Manually inject an expired entry
      (swap! cache/score-cache assoc token
             {:result    result
              :cached-at (- (System/currentTimeMillis)
                            (+ cache/cache-ttl-ms 1000))})
      ;; cache-get should treat it as expired
      (is (nil? (cache/cache-get token)))
      ;; cache-evict-expired! should remove it entirely
      (cache/cache-evict-expired!)
      (is (nil? (get @cache/score-cache token))))))

(deftest cache-evict-keeps-fresh
  (testing "Eviction keeps entries that are still within TTL"
    (let [token "tok-fresh"
          result {:score 600}]
      (cache/cache-put! token result)
      (cache/cache-evict-expired!)
      (is (= result (cache/cache-get token))))))
