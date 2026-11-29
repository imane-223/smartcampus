# Conventions SmartCampus

## Code et API

- Les modules Java s’organisent par domaine. Les contrôleurs traduisent HTTP, les services portent les règles et les transactions, les DTO définissent les échanges.
- Tables et colonnes en français sans accents. Identifiants `bigint` générés par la base. Valeurs d’énumération en majuscules. Routes sous `/api`.
- Les corps à écrire sont validés par Jakarta Validation. Les erreurs exposent `status`, `code`, `message`, `path`, `timestamp` et les éventuelles erreurs de champ ou une date de nouvelle tentative.
- Les listes volumineuses sont paginées. Le client lit les codes d’erreur stables. Le frontend reste organisé dans `api`, `session`, `temps`, `composants` et `pages`.

## Données et migrations

Flyway gère le schéma. Hibernate utilise `ddl-auto=validate`. Une migration appliquée reste immuable. V1 à V3 contiennent le schéma initial, V4 le catalogue, V5 les profils des comptes, V6 le cycle de réservation et les notifications, V7 les paramètres, signalements et annonces.

Le modèle garde les identifiants de réservation et de compte. Dans le schéma, `reservations.utilisateur_id` et `reservations.motif` correspondent au demandeur et à la justification du cahier des charges. `espaces.libelle` correspond au nom d’espace. Les catégories et bâtiments ont leur propre identifiant et les espaces les référencent. Les références empêchent de supprimer une catégorie ou un bâtiment encore utilisé.

## Horodatage

Les données sont stockées en `timestamptz` et exposées en UTC. Les services injectent `Clock`. Le fuseau du campus est configuré sous `smartcampus.reservation.fuseau` et contrôlé au démarrage. Les parties de journée et les durées se calculent côté serveur. Le navigateur utilise les décalages fournis par `GET /api/reservations/regles` pour les heures du campus. Les périodes sont semi-ouvertes `[debut, fin)`.

## Comptes et sécurité

L’authentification utilise une session serveur, BCrypt et un jeton CSRF relu à chaque requête modifiante. Le serveur valide le statut et la version de session du compte avant de traiter sa requête. Un changement du rôle, du courriel, de l’état du compte ou du mot de passe invalide ses sessions. Le changement de mot de passe temporaire se fait dans `Mon compte`.

L’API exige le domaine `@usms.ma` pour tous les rôles. Elle filtre les données personnelles des réservations dans le planning par auteur ou privilège administrateur. Les secrets se passent par les variables d’environnement lors du démarrage. Les mots de passe documentés sont des exemples valables uniquement pour les données fictives de démonstration.

## Réservations et blocages

- Le statut persistant d’une demande est `EN_ATTENTE`, `CONFIRMEE`, `REFUSEE` ou `ANNULEE`. `TERMINEE` se déduit d’une confirmation dont la fin est passée.
- Le service valide le créneau, puis prend les décisions sur la confirmation, le refus ou l’annulation. Seul un administrateur distinct du demandeur peut confirmer. La confirmation rend le créneau indisponible et refuse les demandes en attente qui chevauchent le créneau.
- Toute écriture sur le planning d’un espace commence en verrouillant la ligne de l’espace. Une opération touchant plusieurs espaces les verrouille par identifiant croissant. Les contraintes d’exclusion PostgreSQL garantissent aussi l’absence de chevauchements entre confirmations ou entre blocages actifs.
- L’aperçu d’un blocage fournit les réservations confirmées à annuler. Lors de la confirmation, les identifiants de l’aperçu sont revérifiés sous verrou. Le blocage, les annulations et les notifications sont dans la même transaction. L’historique conserve la date de levée.
- Les règles de délai et de durée initiales viennent de la configuration. Les paramètres modifiés dans l’administration sont conservés en base avec l’auteur et la date.

## Frontend et tests

Les formulaires ont des libellés, les erreurs sont annoncées et le titre reçoit le focus au changement de page. Le serveur reste la référence pour les droits, les décisions métier et les statuts. Les animations respectent la préférence de mouvement réduit.

La suite backend associe JUnit 5 et Mockito, H2 pour les appels SQL portables et PostgreSQL Testcontainers pour les contraintes et les flux réels. Les tests MockMvc utilisent le cookie et l’en-tête CSRF. La suite frontend utilise Vitest et Testing Library.
