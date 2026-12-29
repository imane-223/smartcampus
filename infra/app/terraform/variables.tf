variable "prefix" {
  description = "Préfixe des ressources Docker"
  type        = string
  default     = "smartcampus-app"
}

variable "docker_host" {
  description = "Adresse du moteur Docker ; null = valeur par défaut du provider ou DOCKER_HOST"
  type        = string
  default     = null
}

variable "ssh_public_key" {
  description = "Clé publique autorisée à se connecter aux serveurs (utilisateur deploy)"
  type        = string
}

variable "db_name" {
  type    = string
  default = "smartcampus_demo"
}

variable "db_user" {
  type    = string
  default = "smartcampus"
}

variable "db_password" {
  description = "Mot de passe PostgreSQL, fourni par TF_VAR_db_password"
  type        = string
  sensitive   = true
}

variable "front_port" {
  description = "Port de l'interface sur le poste"
  type        = number
  default     = 8091
}

variable "ssh_ports" {
  description = "Ports SSH des serveurs sur le poste"
  type        = map(number)
  default = {
    api   = 2231
    front = 2232
  }
}
