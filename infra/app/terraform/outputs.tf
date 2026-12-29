output "front_url" {
  value = "http://127.0.0.1:${var.front_port}"
}

output "inventaire" {
  value = local_file.inventaire.filename
}
