# Vérification du repo de référence par rapport aux directives du TP

Repo analysé : `mohamedYoussfi/event-sourcing-cqrs-spring-axon-app` (branche par défaut).
Vidéo : « EVENT SOURCING & CQRS avec Spring et Axon 2025 - Master II-BDCC ». Seul le titre a pu
être récupéré (pas de description ni de transcription accessibles), donc l'analyse porte sur le code.

Légende : ✅ conforme · ⚠️ conforme avec un écart (nommage, détail) · ❌ non conforme ou absent

## 1. Initialisation et dépendances

| Directive | Repo | Statut |
|---|---|---|
| Spring Boot, Java 21 | Boot 3.4.2, `java.version=21` | ✅ |
| Web, Data JPA, PostgreSQL, Lombok | présents | ✅ |
| Axon Framework | `axon-spring-boot-starter` 4.10.3 | ✅ |
| SpringDoc OpenAPI (Swagger UI) | `springdoc-openapi-starter-webmvc-ui` 2.8.4 | ✅ |
| Exclusion temporaire de `axon-server-connector` | bloc présent mais commenté (état final, étape 7) | ✅ |
| — | dépendances en trop : H2, Spring REST Docs, plugin Asciidoctor | ⚠️ |

## 2. Côté commande

| Directive | Repo | Statut |
|---|---|---|
| Sous-packages controllers / commands / dto / aggregates / events | `command/{controllers,commands,aggregates}`, DTO et events dans `commons/` | ⚠️ |
| `AccountCommandController` + `CommandGateway.send` | oui | ✅ |
| — | injecte aussi un bean `AccountAggregate` et l'expose sur `/accountAggregate`. Un agrégat Axon n'est pas un singleton, donc l'endpoint renvoie un objet vide | ❌ |
| `AddAccountCommand` | s'appelle `CreateAccountCommand` | ⚠️ |
| `CreditAccountCommand`, `DebitAccountCommand`, `UpdateAccountStatusCommand` | présentes | ✅ |
| Commandes immuables | classes `@Getter @AllArgsConstructor` sans setters, mais champs non `final` | ⚠️ |
| `@TargetAggregateIdentifier` | oui | ✅ |
| `@Aggregate` + `@AggregateIdentifier` | oui | ✅ |
| `@CommandHandler` + `AggregateLifecycle.apply()` | oui | ✅ |
| Règle « solde positif » | solde initial `< 0` refusé | ✅ |
| Règle « compte activé » | vérifiée pour le débit et le crédit (le message d'erreur du crédit parle de « debited », copier-coller) | ⚠️ |
| Règle « solde suffisant » | oui | ✅ |
| — | aucun contrôle sur un montant négatif ou nul : un débit de −100 crédite le compte | ❌ |
| `@EventSourcingHandler` | oui, pour les 4 événements | ✅ |

## 3. Événements

| Directive | Repo | Statut |
|---|---|---|
| `AccountCreatedEvent`, `AccountCreditedEvent`, `AccountDebitedEvent`, `AccountStatusUpdatedEvent` | présents (records) | ✅ |
| `AccountActivatedEvent` | **absent**. Le compte reste `CREATED` et doit être activé manuellement via `updateStatus` | ❌ |
| Payload des événements en JSON via Jackson | `axon.serializer.events=jackson` | ✅ |

## 4. PostgreSQL et Docker Compose

| Directive | Repo | Statut |
|---|---|---|
| `docker-compose.yml` avec PostgreSQL + PgAdmin | fichier nommé `compose.yaml` | ⚠️ |
| `application.properties` vers PostgreSQL | oui | ✅ |
| Conserver l'historique de l'Event Store | `spring.jpa.hibernate.ddl-auto=create` recrée les tables à chaque démarrage. En mode Event Store JPA, **l'historique est perdu** | ❌ |

## 5. Côté lecture

| Directive | Repo | Statut |
|---|---|---|
| Entités `Account` et `AccountOperation` | `Account` et **`Operation`** | ⚠️ |
| `AccountRepository`, `AccountOperationRepository` | `AccountRepository`, **`OperationRepository`** | ⚠️ |
| `AccountEventHandler` avec `@EventHandler` | oui, met à jour la base de lecture | ✅ |
| `GetAllAccountsQuery`, `GetAccountStatementQuery` | `GetAllAccounts`, `GetAccountStatement` | ⚠️ |
| `AccountQueryController` + `QueryGateway` | oui | ✅ |
| `AccountQueryHandler` + `@QueryHandler` qui retourne des DTOs | oui (`AccountStatement` contient les entités) | ✅ |

## 6. Temps réel (SSE)

| Directive | Repo | Statut |
|---|---|---|
| Reactor Core + endpoint `watch` | `GET /query/accounts/watch/{accountId}` en `text/event-stream` | ✅ |
| Retourne un `Flux<AccountOperation>` | retourne un `Flux<AccountEvent>` (DTO générique) | ⚠️ |
| `QueryUpdateEmitter` pour chaque nouvelle opération | oui, mais avec le filtre `e -> true` : un client abonné au compte A **reçoit aussi les événements des autres comptes** | ❌ |
| — | le résultat initial est un `AccountEvent` vide, donc le premier message SSE est un objet vide | ⚠️ |

## 7. Axon Server

| Directive | Repo | Statut |
|---|---|---|
| Exclusion de `axon-server-connector` retirée | oui | ✅ |
| Axon Server dans Docker Compose (8024) | `axoniq/axonserver`, ports 8024 et 8124, mode standalone | ✅ |
| Connexion gRPC | par défaut sur `localhost:8124` (implicite) | ✅ |

## Bilan

Le repo couvre l'**architecture** demandée (CQRS, Event Sourcing, projection, SSE, Axon Server). Il
présente cependant des **écarts** par rapport à l'énoncé :

- **Manquant** : `AccountActivatedEvent` (pas d'activation à la création).
- **Bugs fonctionnels** : SSE non filtré par compte, montants négatifs acceptés, endpoint `/accountAggregate` incohérent.
- **Configuration** : `ddl-auto=create` contredit « conserver l'historique de l'Event Store ».
- **Nommage différent** de l'énoncé : `CreateAccountCommand`, `Operation`, `OperationRepository`, `GetAllAccounts`, `GetAccountStatement`, `Flux<AccountEvent>`, `compose.yaml`.

Tous ces points sont corrigés dans ce projet (voir [README.md](README.md)).
