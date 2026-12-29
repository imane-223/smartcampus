terraform {
  required_version = ">= 1.10, < 2.0"

  # Le chemin de l'état est donné à l'initialisation (-backend-config="path=...")
  # pour qu'il survive au nettoyage de l'espace de travail Jenkins.
  backend "local" {}

  required_providers {
    docker = {
      source  = "kreuzwerker/docker"
      version = "~> 4.2.0"
    }
    local = {
      source  = "hashicorp/local"
      version = "~> 2.5"
    }
  }
}

provider "docker" {
  host = var.docker_host
}
