# Comptes bancaires : Event Sourcing & CQRS avec Spring Boot, Axon Framework et Axon Server

Application de gestion de comptes bancaires. Elle permet de créer un compte (activé automatiquement),
de le créditer, de le débiter, de changer son statut, de consulter le relevé et l'Event Store, et de
suivre les opérations en temps réel (SSE).

Stack : Java 21 · Spring Boot 3.4 · Axon Framework 4.10 · Axon Server · PostgreSQL · Reactor · SpringDoc.

## Architecture

```
            ┌──────────── CÔTÉ COMMANDE ────────────┐          ┌────────────── CÔTÉ LECTURE ──────────────┐
 REST ───▶  AccountCommandController                │          │  AccountQueryController  ◀─── REST / SSE
            │   CommandGateway.send(...)            │          │     QueryGateway.query / subscriptionQuery
            ▼                                       │          │              ▲
         AccountAggregate                           │          │     AccountQueryHandler (@QueryHandler)
          @CommandHandler  = fonction de décision   │          │              ▲  lit
          @EventSourcingHandler = fonction d'évol.  │          │     PostgreSQL : Account, AccountOperation
            │ AggregateLifecycle.apply(event)       │          │              ▲  écrit
            ▼                                       │          │     AccountEventHandler (@EventHandler)
        ┌────────── Event Store ──────────┐         │          │       + QueryUpdateEmitter ──▶ SSE (Flux)
        │ Axon Server (gRPC 8124)         │─────────┼──────────┼──────────────┘
        │  ou PostgreSQL (profil "jpa")   │  événements        │
        └─────────────────────────────────┘                    └──────────────────────────────────────────┘
```

## Structure

```
src/main/java/ma/sdia/accounts
├── AccountsApplication.java
├── commons/
│   ├── enums/         AccountStatus, OperationType
│   └── events/        AccountCreatedEvent, AccountActivatedEvent, AccountCreditedEvent,
│                      AccountDebitedEvent, AccountStatusUpdatedEvent
├── command/
│   ├── controllers/   AccountCommandController
│   ├── commands/      AddAccountCommand, CreditAccountCommand, DebitAccountCommand, UpdateAccountStatusCommand
│   ├── dto/           *RequestDTO
│   └── aggregates/    AccountAggregate
└── query/
    ├── entities/      Account, AccountOperation
    ├── repositories/  AccountRepository, AccountOperationRepository
    ├── queries/       GetAllAccountsQuery, GetAccountStatementQuery, WatchAccountOperationsQuery
    ├── dto/           AccountStatementDTO
    ├── handlers/      AccountEventHandler (projection + SSE), AccountQueryHandler
    └── controllers/   AccountQueryController
src/main/resources/static/index.html   petit front-end (comptes, opérations, relevé, flux temps réel)
src/test/java/.../AccountAggregateTest  tests des règles métier (Axon AggregateTestFixture)
```

## Règles métier (dans `AccountAggregate`)

- Le solde initial doit être ≥ 0 et la devise est obligatoire.
- À la création, deux événements sont émis : `AccountCreatedEvent` (CREATED) puis `AccountActivatedEvent` (ACTIVATED).
- Crédit et débit : le compte doit être `ACTIVATED` et le montant doit être > 0.
- Débit : le solde doit être suffisant.
- Changement de statut : le nouveau statut doit être différent de l'actuel, et le retour à `CREATED` est interdit.

Une violation renvoie une réponse HTTP 400 avec le message d'erreur (`@ExceptionHandler` dans chaque contrôleur).

## Lancement

Prérequis : Docker et Java 21. Maven n'est pas nécessaire, le wrapper `mvnw` est fourni.

```bash
# 1. Infrastructure : PostgreSQL (hôte 5433), PgAdmin (8088), Axon Server (8024 / 8124)
docker compose up -d

# 2. Application (mode Axon Server, étape 7)
./mvnw spring-boot:run          # Windows : mvnw.cmd spring-boot:run
```

> Le conteneur PostgreSQL est exposé sur le port **5433** pour ne pas entrer en conflit avec un
> PostgreSQL déjà installé sur la machine. On peut changer la base avec `DB_URL`, `DB_USER` et `DB_PASSWORD`.

### Mode sans Axon Server (étapes 1 à 6)

L'Event Store est alors stocké dans PostgreSQL (tables `domain_event_entry`, `token_entry`…).
Deux possibilités :

- profil Spring `jpa` : `./mvnw spring-boot:run -Dspring-boot.run.profiles=jpa` (`axon.axonserver.enabled=false`) ;
- ou, comme dans le TP, décommenter l'`<exclusion>` de `axon-server-connector` dans le `pom.xml`.

### URLs

| Service | URL |
|---|---|
| Front-end temps réel | http://localhost:8066 |
| Swagger UI | http://localhost:8066/swagger-ui.html |
| Axon Server dashboard | http://localhost:8024 |
| PgAdmin | http://localhost:8088 (admin@admin.com / admin, hôte `postgres`, port 5432, admin / 1234) |

## API

| Méthode | Endpoint | Corps / rôle |
|---|---|---|
| POST | `/commands/accounts/add` | `{"initialBalance":1000,"currency":"MAD"}` → id du compte |
| POST | `/commands/accounts/credit` | `{"accountId":"…","amount":500}` |
| POST | `/commands/accounts/debit` | `{"accountId":"…","amount":200}` |
| PUT | `/commands/accounts/status` | `{"accountId":"…","status":"SUSPENDED"}` |
| GET | `/commands/accounts/events/{id}` | événements de l'agrégat dans l'Event Store |
| GET | `/query/accounts/all` | liste des comptes (base de lecture) |
| GET | `/query/accounts/statement/{id}` | relevé : compte + opérations |
| GET | `/query/accounts/watch/{id}` | **SSE** : historique puis opérations en temps réel |

Exemple rapide :

```bash
ID=$(curl -s -X POST localhost:8066/commands/accounts/add -H 'Content-Type: application/json' \
     -d '{"initialBalance":1000,"currency":"MAD"}')
curl -N localhost:8066/query/accounts/watch/$ID &          # flux SSE
curl -X POST localhost:8066/commands/accounts/credit -H 'Content-Type: application/json' \
     -d "{\"accountId\":\"$ID\",\"amount\":500}"
```

## Captures d'écran (tests avec Swagger UI)

### Endpoints exposés

Swagger UI (http://localhost:8066/swagger-ui.html) liste les deux contrôleurs de CQRS :
`account-command-controller` pour l'écriture (`/commands/...`) et `account-query-controller`
pour la lecture (`/query/...`).

![Endpoints Swagger](docs/screenshots/01-swagger-endpoints.png)

### Créer un compte : `POST /commands/accounts/add`

Corps de la requête : solde initial 20000 MAD.

![Requête de création de compte](docs/screenshots/02-swagger-add-request.png)

Réponse **200** : le corps contient l'identifiant (UUID) du compte créé. C'est l'identifiant de
l'agrégat, généré par le contrôleur puis renvoyé par le `CommandGateway`.

![Réponse de création de compte](docs/screenshots/03-swagger-add-response.png)

### Lister les comptes : `GET /query/accounts/all`

La requête est traitée par le `QueryGateway` et lue dans la base de lecture (projection). Le
compte qui vient d'être créé (`9e119739-…`, solde 20000) apparaît avec le statut **ACTIVATED**,
car l'agrégat émet `AccountCreatedEvent` puis `AccountActivatedEvent`. Les autres comptes
montrent les effets des opérations précédentes : solde après crédit et débit, statut `BLOCKED`.

![Liste des comptes](docs/screenshots/04-swagger-all-accounts.png)

## Notes techniques

- **Sérialisation** (comme le repo de référence) : `axon.serializer.events=jackson`, donc les payloads
  des événements sont stockés en JSON dans l'Event Store. `axon.serializer.messages=xstream` pour les
  commandes, requêtes et réponses : XStream conserve les types (par exemple une réponse `List<Account>`).
  XStream ne gère pas les `record` Java, c'est pourquoi les commandes, les requêtes et `AccountStatementDTO`
  sont des classes Lombok (`@Getter @AllArgsConstructor`, champs `final`). Les événements restent des
  `record`, car ils passent par Jackson.
- **Consistance à terme** : le modèle de lecture est mis à jour de manière asynchrone (tracking event
  processor). Une lecture faite juste après une commande peut donc encore montrer l'ancien état.
- **Replay** : `AccountEventHandler` (processing group `accounts-projection`) définit un `@ResetHandler`
  qui vide la base de lecture avant de rejouer les événements.
- `ddl-auto=update` conserve l'Event Store JPA et les tokens entre deux redémarrages.

Voir [VERIFICATION.md](VERIFICATION.md) pour l'analyse de conformité du repo de référence.
