(ns scoring-engine.core
  "Application entry point — mount-managed lifecycle for the Jetty server
   and database connection pool."
  (:require [mount.core :as mount :refer [defstate]]
            [ring.adapter.jetty :as jetty]
            [taoensso.timbre :as log]
            [scoring-engine.routes :as routes]
            [scoring-engine.db :as db])
  (:gen-class))

;; ---------------------------------------------------------------------------
;; Server state
;; ---------------------------------------------------------------------------

(defn- server-port
  "Read the port from the PORT env var, defaulting to 3000."
  []
  (Integer/parseInt (or (System/getenv "PORT") "3000")))

(defstate server
  :start (let [port (server-port)]
           (log/info "Starting scoring-engine on port" port)
           (db/ensure-schema!)
           (jetty/run-jetty (routes/app)
                            {:port  port
                             :join? false}))
  :stop  (do (log/info "Stopping scoring-engine")
             (.stop server)))

;; ---------------------------------------------------------------------------
;; -main
;; ---------------------------------------------------------------------------

(defn -main
  "Entry point — start all mount states."
  [& _args]
  (mount/start)
  (log/info "scoring-engine is ready"))
