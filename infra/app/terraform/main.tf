resource "docker_network" "app" {
  name = "${var.prefix}-net"
}

# ---------- Base de données ----------

resource "docker_image" "postgres" {
  name         = "postgres:16"
  keep_locally = true
}

resource "docker_volume" "db" {
  name = "${var.prefix}-pgdata"
}

resource "docker_container" "db" {
  name    = "${var.prefix}-db"
  image   = docker_image.postgres.image_id
  restart = "unless-stopped"

  env = [
    "POSTGRES_DB=${var.db_name}",
    "POSTGRES_USER=${var.db_user}",
    "POSTGRES_PASSWORD=${var.db_password}",
    "TZ=UTC",
  ]

  volumes {
    volume_name    = docker_volume.db.name
    container_path = "/var/lib/postgresql/data"
  }

  networks_advanced {
    name    = docker_network.app.name
    aliases = ["db"]
  }

  healthcheck {
    test     = ["CMD-SHELL", "pg_isready -h 127.0.0.1 -U ${var.db_user} -d ${var.db_name}"]
    interval = "5s"
    timeout  = "3s"
    retries  = 10
  }

  # Ansible ne démarre l'API qu'une fois la base prête.
  wait         = true
  wait_timeout = 90
}

# ---------- Serveurs Ubuntu vierges, configurés ensuite par Ansible ----------

resource "docker_image" "serveur" {
  name = "${var.prefix}-serveur:24.04"

  build {
    context = "${path.module}/serveur"
  }

  triggers = {
    sources = sha1(join("", [
      for f in sort(fileset("${path.module}/serveur", "*")) : filesha1("${path.module}/serveur/${f}")
    ]))
  }
}

resource "docker_container" "serveur" {
  for_each = var.ssh_ports

  name     = "${var.prefix}-${each.key}"
  hostname = each.key
  image    = docker_image.serveur.image_id
  restart  = "unless-stopped"
  init     = true

  networks_advanced {
    name    = docker_network.app.name
    aliases = [each.key]
  }

  ports {
    internal = 22
    external = each.value
    ip       = "127.0.0.1"
  }

  dynamic "ports" {
    for_each = each.key == "front" ? [var.front_port] : []
    content {
      internal = 80
      external = ports.value
      ip       = "127.0.0.1"
    }
  }

  upload {
    file    = "/home/deploy/.ssh/authorized_keys"
    content = "${trimspace(var.ssh_public_key)}\n"
  }
}

# ---------- Inventaire lu par Ansible ----------

resource "local_file" "inventaire" {
  filename        = abspath("${path.module}/../../ansible/inventory/hosts.ini")
  file_permission = "0644"

  content = templatefile("${path.module}/hosts.ini.tftpl", {
    serveurs   = var.ssh_ports
    front_port = var.front_port
    db_name    = var.db_name
    db_user    = var.db_user
  })

  depends_on = [docker_container.serveur, docker_container.db]
}
