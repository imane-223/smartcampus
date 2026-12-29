# SmartCampus

SmartCampus réunit les espaces, les réservations, les signalements et les annonces de l’ENSA Khouribga, Université Sultan Moulay Slimane.

## Démarrer dans VS Code

Prérequis

- JDK 17 avec des données de fuseau IANA **2026c ou ultérieures**. Le wrapper Maven est fourni.
- Node.js 22 LTS avec npm.
- Docker Desktop avec Docker Compose pour PostgreSQL 16 et, si besoin, la boîte de test des e-mails.

Ouvrir Docker Desktop, puis ouvrir le dossier du projet dans VS Code. Créer deux terminaux PowerShell à la racine du projet.

| Terminal | Commande | Rôle |
| --- | --- | --- |
| Backend | `powershell.exe -NoProfile -File .\demarrer.ps1` | Démarre PostgreSQL au besoin et lance l’API Java sur `8081`. |
| Frontend | `powershell.exe -NoProfile -File .\demarrer.ps1 -Service frontend` | Installe les dépendances npm si elles manquent et lance l’interface React sur `5173`. |

`-NoProfile` démarre PowerShell sans les réglages personnels du terminal. `-File .\demarrer.ps1` exécute le script dans le dossier courant. `-Service frontend` demande à ce script de lancer l’interface.

Garder les deux terminaux ouverts. Ouvrir [SmartCampus](http://localhost:5173) une fois le backend démarré. Pour arrêter l’application, saisir `Ctrl+C` dans chaque terminal.

Le script cherche le conteneur `smartcampus-db` sur le poste. Sur une nouvelle installation, il démarre le PostgreSQL du `compose.yaml` sur le port hôte `5433`. Il utilise la base `smartcampus_demo`. L’ancienne base `smartcampus` utilise un schéma différent et nécessite une migration de données dédiée avant d’être utilisée par cette version.

### Configuration manuelle du backend

Sur un poste sans base PostgreSQL locale, `docker compose up -d --wait postgres` démarre la base de démo. Dans un terminal à la racine du projet, configurer les identifiants de l’instance choisie, puis lancer Spring Boot.

```powershell
$env:DB_HOST = '127.0.0.1'
$env:DB_PORT = '5433'
$env:DB_NAME = 'smartcampus_demo'
$env:DB_USER = 'smartcampus'
# Fournir DB_PASSWORD dans ce terminal si le conteneur utilise une valeur différente.
$env:SMARTCAMPUS_DEMO_DATA_ENABLED = 'true'
.\mvnw.cmd spring-boot:run
```

Sous Linux, exporter les mêmes variables, puis lancer `sh ./mvnw spring-boot:run`. Spring applique les migrations Flyway et valide le schéma avec Hibernate. La vérification de santé est disponible sur `http://localhost:8081/actuator/health`.

La garde de fuseau refuse un JDK aux données périmées. Pour une démo locale uniquement, `SMARTCAMPUS_FUSEAU_SI_ANTERIEURES=ALERTER` permet de démarrer avec un avertissement. Le calcul des horaires peut être décalé dans ce mode.

### Frontend

Dans un autre terminal

```powershell
cd frontend
npm ci
npm run dev
```

Ouvrir [SmartCampus](http://localhost:5173). Vite relaie `/api` vers `http://127.0.0.1:8081`. Pour un backend sur un autre port, renseigner `VITE_API_TARGET` dans `frontend/.env.local` puis relancer Vite. En déploiement, servir le contenu de `frontend/dist` et relayer `/api` sur la même origine.

## Notifications par e-mail

Pour tester l’envoi avec les comptes fictifs, lancer cette variante dans le terminal backend.

```powershell
powershell.exe -NoProfile -File .\demarrer.ps1 -CourrielsLocaux
```

Ouvrir la [boîte Mailpit](http://localhost:8025). Par exemple, se connecter comme étudiant, déposer un signalement puis l’ouvrir en administration et changer son statut. Le premier e-mail est destiné à l’administration. Le second est destiné à l’étudiant. Les deux restent dans Mailpit. La commande frontend est la même.

Pour un environnement institutionnel, désactiver les données de démonstration et définir dans l’environnement du backend `SMARTCAMPUS_COURRIEL_ENABLED=true`, `SMTP_HOST`, `SMTP_PORT`, `SMTP_FROM`, `SMTP_USER` et `SMTP_PASSWORD`. Les valeurs par défaut sont le port `587`, l’authentification (`SMTP_AUTH=true`) et STARTTLS obligatoire (`SMTP_TLS=true`). Utiliser une adresse d’expédition autorisée par le serveur SMTP de l’établissement. Conserver le mot de passe dans les secrets de l’environnement de déploiement.

Les notifications de réservation et de signalement restent disponibles dans l’application. Quand les e-mails sont activés, les nouvelles notifications sont mises en file dans PostgreSQL et les échecs SMTP sont réessayés jusqu’à cinq tentatives.

## Comptes fictifs de démonstration

| Rôle | Courriel | Mot de passe |
| --- | --- | --- |
| Administrateur | `admin@usms.ma` | `Admin-Demo-2026` |
| Enseignant | `youssef.elamrani@usms.ma` | `Prof-Demo-2026` |
| Étudiante | `salma.bennani@usms.ma` | `Etudiant-Demo-2026` |
| Étudiant | `omar.idrissi@usms.ma` | `Etudiant-Demo-2026` |

Le script active le mode démo pour la base locale. Les comptes et les espaces sont chargés sur les tables vides. Le jeu d’activité est chargé une fois si les comptes et les salles de démo sont présents. Il ajoute des réservations dans plusieurs salles sur les 30 derniers jours et les sept jours à venir, 12 signalements et trois annonces. Les exemples portent la mention `[Démo]`. Ouvrir **Administration → Tableau de bord** pour voir ces données dans les statistiques.

Les comptes existants de la version V3 gardent leur identifiant et leur hachage. V5 normalise leur adresse vers `@usms.ma`, avec un alias unique si le courriel cible existe déjà. Vérifier et corriger ces adresses dans **Comptes** avant toute utilisation avec des comptes institutionnels. Désactiver le mode démo sur un environnement hébergé ou commun.

## Parcours

| Module | Dans l’application |
| --- | --- |
| Comptes | Création unitaire, import CSV UTF-8, édition des rôles, désactivation, réinitialisation et changement du mot de passe. Le mot de passe temporaire est changé à la première connexion. |
| Espaces | Recherche par catégorie, bâtiment, capacité, statut et disponibilité. L’administration crée et modifie les espaces et distingue actif, maintenance et archivé. |
| Catégories et bâtiments | Ajout, modification et suppression depuis **Administration → Catégories et bâtiments**. Réaffecter les espaces associés avant une suppression. |
| Réservations | Demande motivée, décision par un autre administrateur si le demandeur est lui-même administrateur, historique et annulation avec motif. Le premier créneau confirmé fait refuser les demandes concurrentes. Les délais initiaux sont de 8 h, 30 jours et 24 h pour l’annulation par le demandeur. |
| Blocages | Aperçu des réservations touchées puis confirmation. Les réservations confirmées concernées sont annulées et leurs auteurs reçoivent une notification. La levée conserve le blocage dans l’historique. |
| Signalements | Saisie et suivi par étudiant ou enseignant. Traitement, commentaires et notifications dans l’application. |
| Annonces | Publication, modification et retrait par l’administration. Une fiche PDF facultative de 5 Mo maximum peut être ajoutée, remplacée ou retirée. Les destinataires des annonces en cours peuvent la télécharger. |
| Tableau de bord | Demandes en attente, sept jours à venir, signalements ouverts, période, salle, statut, taux de refus et export CSV. |
| Paramètres | Modification des horaires, délais et limites depuis l’administration. |

Les deux logos repris dans `frontend/public/identite` proviennent des fichiers `logo_ENSA.png` et `logo_USMS.webp` fournis dans le projet. Les couleurs de l’interface sont définies dans `frontend/src/styles.css`.

## Partager avec l’équipe

Le code source, les migrations Flyway, les logos, le wrapper Maven, le fichier `package-lock.json`, Docker Compose et le `Jenkinsfile` permettent à chaque membre de préparer son environnement. Partager ces fichiers dans le dépôt Git de l’équipe en s’appuyant sur le `.gitignore`. Chaque membre peut lancer sa propre base de démonstration. Garder les dépendances locales (`node_modules`, `target`), les sauvegardes PostgreSQL et les secrets SMTP hors du dépôt.

## Vérifications et intégration continue

```powershell
.\mvnw.cmd test
cd frontend
npm run build
npm test
```

Le backend utilise JUnit 5 et Mockito. H2 couvre les accès simples aux notifications. Les tests d’intégration utilisent un conteneur PostgreSQL 16 afin de vérifier les migrations Flyway et les contraintes propres à PostgreSQL.

Dans le dépôt distant, configurer la protection de `main` avec revue obligatoire et vérifications réussies. Préfixer les commits avec la clé Jira `SC-n` correspondante.

## Lancer toute l’application avec Docker Compose

```powershell
docker compose up --build
```

L’interface est sur `http://localhost:8090` et relaie `/api` vers l’API. Compose utilise la même base de démonstration que `demarrer.ps1`.

## Pipeline Jenkins et déploiement

Le `Jenkinsfile` contient 13 étapes. Les étapes 1 à 5 construisent et testent l’application. Les étapes 6 à 11 contrôlent Terraform et Ansible sans rien créer. Jenkins demande ensuite « Appliquer le déploiement ? ». Après accord, Terraform crée le réseau, la base et deux serveurs Ubuntu, puis Ansible installe l’API et l’interface et vérifie leurs réponses. L’application déployée est sur `http://localhost:8091`.

| Dossier | Contenu |
| --- | --- |
| `infra/terraform` | Laboratoire Nginx du TP, seulement contrôlé par Jenkins |
| `infra/app/terraform` | Réseau, PostgreSQL et serveurs `api` et `front` |
| `infra/ansible` | Rôles `api` et `front`, vérification finale |

À préparer dans Jenkins

- Un agent **Linux** installé sur la machine qui exécute Docker (sous Windows, dans WSL avec l’intégration Docker Desktop), avec JDK 17, Node.js 22, Docker, Terraform 1.10 ou plus, Ansible et `ansible-lint`.
- L’identifiant `smartcampus-db-password`, de type texte secret. PostgreSQL ne le lit qu’à la création de son volume : le changer ensuite demande aussi de le modifier dans la base.
- L’identifiant `smartcampus-ssh`, de type clé SSH privée sans phrase secrète, avec l’utilisateur `deploy`.
- Les plugins Pipeline, Git, JUnit, Timestamper, Credentials Binding et SSH Credentials.

L’état Terraform est conservé dans `~/.smartcampus/terraform.tfstate` du compte Jenkins. Il contient le mot de passe de la base et reste hors du dépôt.

Voir [les conventions](docs/conventions.md) pour les choix de données, d’autorisation et d’horodatage.
