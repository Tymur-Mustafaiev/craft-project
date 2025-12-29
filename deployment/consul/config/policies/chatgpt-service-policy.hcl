description = "Policy for chatgpt-service"
service "chatgpt-service" {
  policy = "write"
}
service_prefix "" {
  policy = "read"
}
key_prefix "config/chatgpt-service/" {
  policy = "read"
}
