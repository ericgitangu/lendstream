(ns scoring-engine.cache
  "In-memory cache with TTL eviction.")

(def score-cache (atom {}))

(def cache-ttl-ms (* 5 60 1000))

(defn- expired?
  [now ttl-ms {:keys [cached-at]}]
  (>= (- now cached-at) ttl-ms))

(defn cache-get
  "Retrieve a cached result by token, or nil if missing/expired."
  [token]
  (when-let [entry (get @score-cache token)]
    (when-not (expired? (System/currentTimeMillis) cache-ttl-ms entry)
      (:result entry))))

(defn cache-put!
  "Store a scoring result under `token` with the current timestamp."
  [token result]
  (swap! score-cache assoc token {:result    result
                                  :cached-at (System/currentTimeMillis)}))

(defn cache-evict-expired!
  "Remove all entries whose TTL has elapsed."
  []
  (let [now (System/currentTimeMillis)]
    (swap! score-cache
           (fn [cache]
             (into {}
                   (remove (fn [[_ v]] (expired? now cache-ttl-ms v)))
                   cache)))))

(defn cache-clear!
  "Drop all entries — useful for tests."
  []
  (reset! score-cache {}))
