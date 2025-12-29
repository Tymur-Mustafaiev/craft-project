description = "Policy for auth-service"
service "auth-service" {
  policy = "write"
}
service_prefix "" {
  policy = "read"
}
key_prefix "config/auth-service/" {
  policy = "read"
}
