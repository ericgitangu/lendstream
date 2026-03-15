output "service_urls" {
  value = {
    for name, svc in local.all_services :
    name => svc.uri
  }
}

output "api_gateway_url" {
  value = google_cloud_run_v2_service.api_gateway.uri
}
