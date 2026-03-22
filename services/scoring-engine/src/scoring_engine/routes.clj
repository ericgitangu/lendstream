(ns scoring-engine.routes
  "Reitit router definition with Ring middleware stack."
  (:require [reitit.ring :as ring]
            [ring.middleware.json :refer [wrap-json-response wrap-json-body]]
            [scoring-engine.handlers :as handlers]
            [scoring-engine.middleware :as mw]))

(defn app-routes
  "Build the Reitit ring router with all API routes."
  []
  (ring/ring-handler
   (ring/router
    [["/api/v1/score"
      ["/health" {:get {:handler handlers/health}
                  :conflicting true}]
      ["/initiate" {:post {:handler handlers/initiate-score}
                    :conflicting true}]
      ["/adjust" {:post {:handler handlers/adjust-score}
                  :conflicting true}]
      ["/:token" {:get {:handler handlers/get-score}}]]]
    {:conflicts (fn [_] nil)})
   ;; Default 404 handler
   (ring/create-default-handler
    {:not-found (constantly {:status  404
                             :headers {"Content-Type" "application/json"}
                             :body    "{\"error\":{\"code\":\"NOT_FOUND\",\"message\":\"Route not found\"}}"})})))

(defn app
  "Compose the router with middleware. Middleware wraps outside-in:
   error-handling -> correlation-id -> metrics -> json."
  []
  (-> (app-routes)
      (wrap-json-body)
      (wrap-json-response)
      (mw/wrap-metrics)
      (mw/wrap-correlation-id)
      (mw/wrap-error-handling)))
