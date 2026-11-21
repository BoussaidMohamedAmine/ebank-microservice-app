# E-Bank — Architecture Micro-services avec Spring Cloud, Spring AI, MCP et Angular

Application bancaire construite en **micro-services**. Elle gère des **clients**, leurs **comptes bancaires** et leurs **opérations** (crédit, débit, virement), avec une **authentification par rôles** (administrateur / client). Un **assistant conversationnel (IA)** interroge les micro-services via le protocole **MCP (Model Context Protocol)** ; on peut lui parler depuis l'interface **Angular**, sur **Telegram** ou sur **Discord**. Toute la stack se lance avec **Docker Compose** et une base **PostgreSQL**.

> **Note :** l'interface utilisateur (UI) a été réalisée avec l'aide d'un outil d'intelligence artificielle.

> **Guide complet pas à pas :** ouvrez [`guide/index.html`](guide/index.html) dans un navigateur. Il explique l'architecture, toutes les dépendances, le code de chaque service, le front Angular, Docker, PostgreSQL, les opérations, la sécurité JWT et le dépannage.

---

## Sommaire

- [Fonctionnalités](#fonctionnalités)
- [Démarrage rapide](#démarrage-rapide)
- [Architecture](#architecture)
- [Technologies](#technologies)
- [Les micro-services](#les-micro-services)
- [Sécurité et rôles](#sécurité-et-rôles)
- [Base de données](#base-de-données)
- [Front-end Angular](#front-end-angular)
- [Lancer avec Docker](#lancer-avec-docker)
- [Lancer sans Docker](#lancer-sans-docker)
- [Captures d'écran](#captures-décran)
- [Structure du projet](#structure-du-projet)

---

## Fonctionnalités

| Rôle | Peut | Ne peut pas |
| ---- | ---- | ----------- |
| **Administrateur** | Consulter tous les clients, comptes et opérations (tableau de bord, filtres, recherche) · créer un client et ses identifiants de connexion · ouvrir un compte · utiliser l'assistant IA | Faire une opération (crédit, débit, virement) |
| **Client** | Consulter ses comptes et ses opérations · **créditer, débiter, faire un virement** depuis ses propres comptes (vers un autre de ses comptes ou vers le compte d'un autre client) | Voir les données des autres clients · agir sur un compte qui n'est pas le sien |

Et aussi :

- **Assistant IA** (Spring AI + Ollama) qui répond en langage naturel en appelant les micro-services comme des outils MCP, accessible depuis le web (administrateurs), Telegram et Discord.
- **Interface moderne** : design system violet maison, tableau de bord, historique des opérations groupé par jour, espace client.
- **Résilience** : découverte de services (Eureka), circuit breaker (Resilience4j), healthchecks Docker.

---

## Démarrage rapide

Seul [Docker Desktop](https://www.docker.com/products/docker-desktop/) est nécessaire :

```bash
cp .env.example .env          # sous Windows : copy .env.example .env
docker compose up -d --build
```

Puis ouvrez **http://localhost:8080** et connectez-vous :

| Identifiant | Mot de passe | Espace |
| ----------- | ------------ | ------ |
| `admin` | `admin123` | Administrateur |
| `amine` (ou `mohammed`, `yassine`) | `1234` | Client |

> L'assistant IA a besoin d'**Ollama** sur votre machine : `ollama pull granite4.1:8b` puis `ollama serve` (ou le profil Docker `ollama`, voir plus bas).

---

## Architecture

```
                     ┌───────────────────────┐
                     │   discovery-service   │◀─────── enregistrement de tous les services
                     │     Eureka (8761)     │
                     └───────────────────────┘

┌───────────┐  /api  ┌─────────────────┐   JWT   ┌────────────────────┐
│ Navigateur│───────▶│  angular-front  │────────▶│  gateway-service   │
│admin·client│       │  nginx (8080)   │         │ Spring Cloud (9999)│
└───────────┘        └─────────────────┘         └─────────┬──────────┘
                                                           │
             ┌─────────────────┬───────────────────┬───────┴─────────┐
             ▼                 ▼                   ▼                 ▼
     ┌───────────────┐ ┌────────────────┐ ┌────────────────┐ ┌───────────────┐
     │ auth-service  │ │customer-service│ │ ebank-service  │ │   ebank-bot   │
     │ (8084)        │ │ (8082)         │◀│ (8083)         │ │ (8050)        │
     │ login · JWT   │ │ clients · MCP  │ │ comptes ·      │ │ Spring AI ·   │
     │ rôles · BCrypt│ │                │ │ opérations·MCP │ │ client MCP    │
     └───────┬───────┘ └───────┬────────┘ └───────┬────────┘ └──┬─────┬──────┘
             │                 │   Feign ▲ (token) │             │     │
             ▼                 ▼                   ▼    MCP ◀─────┘     ▼
     ┌──────────────────────────────────────────────────┐        ┌──────────┐
     │ PostgreSQL (5432) : auth_db · customer_db ·      │        │  Ollama  │
     │                     ebank_db                     │        │  (LLM)   │
     └──────────────────────────────────────────────────┘        └──────────┘
                                                Telegram · Discord ──▶ ebank-bot
```

- Le **front** passe toujours par la **gateway** (via nginx `/api` en Docker, `http://localhost:9999` en développement), avec le token JWT dans l'en-tête `Authorization`.
- La **gateway** crée ses routes à partir d'**Eureka** (`/{SERVICE}/**`). Dans Docker, chaque service s'enregistre avec l'IP de son conteneur.
- **auth-service** vérifie les identifiants et signe un **token JWT** (rôle + `customerId`). Les autres services vérifient ce token eux-mêmes, avec le secret partagé.
- **ebank-service** appelle **customer-service** avec **OpenFeign** (en relayant le token) et un **circuit breaker** Resilience4j.
- **customer-service** et **ebank-service** sont des **serveurs MCP** (`@McpTool`) ; **ebank-bot** est le **client MCP** dont l'agent choisit seul les outils à appeler.
- Chaque service a **sa propre base** PostgreSQL (*database per service*).

---

## Technologies

| Couche            | Technologies |
| ----------------- | ------------ |
| Back-end          | Java 21, Spring Boot 4.1.1, Spring Data JPA, Bean Validation, Lombok |
| Micro-services    | Spring Cloud 2025.1.3 : Eureka, Gateway (WebFlux), OpenFeign, Circuit Breaker Resilience4j |
| Sécurité          | Spring Security 7, OAuth2 Resource Server, JWT HS256 (Nimbus), BCrypt |
| Base de données   | PostgreSQL 17 (Docker), H2 en mémoire (local) |
| IA                | Spring AI 2.0.1, MCP Server / MCP Client (streamable HTTP), Ollama (`granite4.1:8b`) ou OpenAI / Groq |
| Bots              | Telegram (`telegrambots-spring-boot-starter`), Discord (`spring-boot-starter-discord` / JDA) |
| Front-end         | Angular 22 (standalone components, signals, control flow `@if`/`@for`, routes chargées à la demande), RxJS, design system CSS maison, Bootstrap Icons |
| Déploiement       | Docker (images multi-étapes), Docker Compose, nginx |
| Documentation     | springdoc-openapi (Swagger UI), guide HTML (`guide/`) |

---

## Les micro-services

### 1. `discovery-service` — port 8761

Serveur **Eureka** (`@EnableEurekaServer`). Tous les autres services s'y enregistrent.

### 2. `gateway-service` — port 9999

**Spring Cloud Gateway**. Les routes sont créées dynamiquement à partir d'Eureka, au format `/{SERVICE-ID}/**` (`/AUTH-SERVICE/…`, `/CUSTOMER-SERVICE/…`, `/EBANK-SERVICE/…`, `/EBANK-BOT/…`). Le **CORS** global est configuré dans `application.yaml`, et le registre est relu toutes les 5 s pour qu'un service redémarré soit routé rapidement.

### 3. `customer-service` — port 8082

Gère les clients (`id`, `name`, `email`). Trois clients de démo : Mohammed, Amine et Yassine.

| Méthode | Endpoint          | Accès              | Description                         |
| ------- | ----------------- | ------------------ | ----------------------------------- |
| GET     | `/customers`      | ADMIN              | Liste des clients                   |
| GET     | `/customers/{id}` | ADMIN ou le client | Un client (404 si inconnu)          |
| POST    | `/customers`      | ADMIN              | Créer un client `{name, email}`     |

Outils MCP : `getAllCustomers`, `getCustomerById`, `saveCustomer`.

### 4. `ebank-service` — port 8083

Gère les comptes bancaires (`id` UUID, `balance`, `createdAt`, `type`, `customerId`) et leurs **opérations** (entité `AccountOperation` : `CREDIT` / `DEBIT`, montant, libellé, solde après, compte lié pour un virement). Données de démo : 4 comptes par client, 3 opérations par compte et un virement.

| Méthode | Endpoint                         | Accès              | Description |
| ------- | -------------------------------- | ------------------ | ----------- |
| GET     | `/accounts`                      | ADMIN              | Tous les comptes |
| GET     | `/accounts/{id}`                 | ADMIN ou titulaire | Un compte, avec son client récupéré via Feign |
| GET     | `/accounts/customer/{id}`        | ADMIN ou titulaire | Les comptes d'un client |
| POST    | `/accounts`                      | ADMIN              | Ouvrir un compte `{type, balance, customerId}` |
| POST    | `/accounts/{id}/credit`          | CLIENT titulaire   | Créditer son compte `{amount, description}` |
| POST    | `/accounts/{id}/debit`           | CLIENT titulaire   | Débiter son compte (400 « Solde insuffisant ») |
| POST    | `/accounts/transfer`             | CLIENT titulaire   | Virement depuis son compte vers n'importe quel compte `{fromAccountId, toAccountId, amount, description}` |
| GET     | `/accounts/{id}/operations`      | ADMIN ou titulaire | Historique d'un compte |
| GET     | `/operations`                    | ADMIN              | Toutes les opérations |
| GET     | `/me/accounts`, `/me/operations` | CLIENT             | Comptes et opérations du client connecté |

- **Virement transactionnel** : le débit et le crédit sont écrits dans la même transaction (tout ou rien).
- **OpenFeign** : relaie le token de l'utilisateur, ou signe un token de service court pour les appels internes (données de démo, outils MCP).
- **Resilience4j** : si `customer-service` est indisponible, `getDefaultCustomer` renvoie un client par défaut.
- **Erreurs** : réponses JSON `{status, message}` (400, 403, 404).

Outils MCP : `getBankAccounts`, `findByCustomerId`, `getBankAccountById`, `saveBankAccount`, `getAccountOperations`.

### 5. `ebank-bot` — port 8050

Agent conversationnel **Spring AI** (`EbankAiAgent`) :

- **ChatClient** avec un _system prompt_ qui oblige le modèle à utiliser les outils et à ne jamais inventer d'identifiant ;
- **mémoire de conversation** séparée par utilisateur et par canal ;
- **outils MCP** fournis par `customer-service` et `ebank-service`.

| Canal | Activation |
| ----- | ---------- |
| REST `GET /chat?query=...` | Toujours actif, **réservé aux administrateurs** (utilisé par le front) |
| Telegram | Si la variable `TELEGRAM_TOKEN` est définie (accepte aussi les images) |
| Discord | Profil Spring `discord` + variable `DISCORD_TOKEN` |

Modèle : **Ollama en local** (`granite4.1:8b`) par défaut ; une configuration **Groq / OpenAI** est disponible en commentaire dans `application.properties`.

### 6. `auth-service` — port 8084

Utilisateurs (mot de passe haché avec **BCrypt**), rôles `ADMIN` / `CLIENT`, et émission des **tokens JWT**.

| Méthode | Endpoint      | Accès    | Description |
| ------- | ------------- | -------- | ----------- |
| POST    | `/auth/login` | public   | `{username, password}` → `{accessToken, tokenType, expiresIn, user}` |
| GET     | `/auth/me`    | connecté | Utilisateur du token |
| GET     | `/auth/users` | ADMIN    | Liste des comptes de connexion |
| POST    | `/auth/users` | ADMIN    | Créer les identifiants d'un client (`customerId`) ; 409 si l'identifiant existe |

---

## Sécurité et rôles

1. Le client se connecte : `auth-service` vérifie le mot de passe et renvoie un **JWT** signé (HS256, valable 8 h) contenant `roles` et, pour un client, `customerId`.
2. Le front envoie ce token à chaque requête (`Authorization: Bearer …`).
3. Chaque service est un **resource server** : il vérifie la signature avec le secret partagé `JWT_SECRET` (401 sinon), puis le rôle et la propriété de la donnée (403 sinon).
4. Un client ne lit que **ses** données et ne fait d'opérations que **sur ses** comptes ; l'administrateur consulte tout mais ne fait aucune opération. Ces règles sont vérifiées **côté serveur** ; les guards Angular ne servent qu'au confort.
5. La déconnexion supprime le token dans le navigateur (JWT sans état).

> **En production :** changez `JWT_SECRET` dans `.env` (valeur longue et aléatoire, identique pour tous les services).

---

## Base de données

- **Docker** : PostgreSQL 17, une base par service (`customer_db`, `ebank_db`, `auth_db`) créées par `docker/postgres/init.sql`. Les données sont conservées dans le volume `pgdata` ; les données de démo ne sont créées que si les tables sont vides.
- **Sans Docker** : chaque service utilise automatiquement **H2 en mémoire** (`spring.datasource.url=${DB_URL:jdbc:h2:mem:...}`).
- **pgAdmin** : `docker compose --profile tools up -d` puis http://localhost:5050 (`admin@ebank.ma` / `admin`).
- **Repartir de zéro** : `docker compose down -v` (supprime les volumes et donc toutes les données).

---

## Front-end Angular

Le dossier `angular-front/` contient une application Angular 22 en _standalone components_.

| Route           | Accès    | Description |
| --------------- | -------- | ----------- |
| `/login`        | public   | Connexion (comptes de démo pré-remplissables) |
| `/accounts`     | ADMIN    | Tableau de bord : indicateurs, tableau des comptes, dernières opérations |
| `/customers`    | ADMIN    | Clients, formulaire **Nouveau client** (fiche + identifiants), ouverture de compte |
| `/operations`   | ADMIN    | Toutes les opérations : indicateurs, filtres crédit / débit / virement, recherche |
| `/chat`         | ADMIN    | Assistant IA |
| `/me`           | CLIENT   | Espace client : solde total, ses comptes, ses dernières opérations |
| `/accounts/:id` | les deux | Détail d'un compte + historique ; formulaire crédit / débit / virement pour le client titulaire, consultation pour l'admin |

- **Authentification** : `AuthService` (token dans le `localStorage`), intercepteur qui ajoute le token, guards par rôle, déconnexion automatique si le token expire.
- **Services** : `AuthService`, `AccountService`, `CustomerService`, `OperationService`, `ChatService` ; URL de la gateway dans `services/api.config.ts`.
- **Composants partagés** : `OperationList` (historique groupé par jour), `Avatar`, pipe `markdown` (réponses du chatbot).
- **Pages chargées à la demande** (`loadComponent`) : bundle initial de 396 kB.

---

## Lancer avec Docker

```bash
cp .env.example .env
docker compose up -d --build
```

| Service | URL |
| ------- | --- |
| **Front Angular** | http://localhost:8080 |
| Gateway | http://localhost:9999 |
| Eureka | http://localhost:8761 |
| PostgreSQL | `localhost:5432` (`ebank` / `ebank`) |
| customer / ebank / auth / bot | ports 8082 / 8083 / 8084 / 8050 |

**Fonctionnement :**

- Un `Dockerfile` multi-étapes par service : build Maven (cache BuildKit), puis image `eclipse-temurin:21-jre-alpine` lancée avec un utilisateur non-root.
- Le front est compilé avec Node puis servi par **nginx**, qui relaie `/api/*` vers la gateway : une seule origine, donc pas de CORS ni d'URL `localhost` en dur.
- `docker-compose.yml` surcharge la configuration par variables d'environnement (URL d'Eureka, base de données, secret JWT, URLs MCP, Ollama) : le code ne change pas.
- Des **healthchecks** imposent l'ordre de démarrage : PostgreSQL et Eureka, puis les services, puis la gateway et le front.

**Variables (`.env`) :** `OLLAMA_BASE_URL`, `OLLAMA_MODEL`, `TELEGRAM_TOKEN`, `DISCORD_TOKEN`, `BOT_PROFILES`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`.

**Ollama dans Docker :**

```bash
docker compose --profile ollama up -d
docker compose exec ollama ollama pull granite4.1:8b
# puis dans .env : OLLAMA_BASE_URL=http://ollama:11434  et  docker compose up -d ebank-bot
```

**Commandes utiles :**

```bash
docker compose ps                            # état et santé des conteneurs
docker compose logs -f ebank-service         # logs d'un service
docker compose up -d --build ebank-service   # reconstruire un seul service
docker compose restart ebank-bot             # après avoir redémarré customer- ou ebank-service
docker compose down                          # tout arrêter (données conservées)
```

---

## Lancer sans Docker

### Prérequis

- **JDK 21**, **Node.js 22.22+ ou 24.15+** et npm
- **Ollama** : `ollama pull granite4.1:8b` puis `ollama serve`

### Back-end (un terminal par service, dans cet ordre)

Sans Docker, les services utilisent H2 en mémoire : PostgreSQL n'est pas nécessaire.

```powershell
cd discovery-service; .\mvnw.cmd spring-boot:run   # 1. Eureka            :8761
cd customer-service;  .\mvnw.cmd spring-boot:run   # 2. Clients           :8082
cd ebank-service;     .\mvnw.cmd spring-boot:run   # 3. Comptes           :8083
cd auth-service;      .\mvnw.cmd spring-boot:run   # 4. Authentification  :8084
cd ebank-bot;         .\mvnw.cmd spring-boot:run   # 5. Chatbot IA        :8050
cd gateway-service;   .\mvnw.cmd spring-boot:run   # 6. Gateway           :9999
```

> Sous Linux ou macOS : `./mvnw spring-boot:run`. Bots : `$env:TELEGRAM_TOKEN="<token>"; $env:DISCORD_TOKEN="<token>"` puis `.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=discord"`.

### Front-end

```bash
cd angular-front
npm install
npm start          # http://localhost:4200
```

### Vérification

L'API exige un token : connectez-vous dans l'interface, ou en ligne de commande :

```bash
G=http://localhost:9999
TOKEN=$(curl -s -X POST $G/AUTH-SERVICE/auth/login -H "Content-Type: application/json" \
        -d '{"username":"admin","password":"admin123"}' | sed 's/.*"accessToken":"\([^"]*\)".*/\1/')

curl -H "Authorization: Bearer $TOKEN" $G/CUSTOMER-SERVICE/customers   # les clients
curl -H "Authorization: Bearer $TOKEN" $G/EBANK-SERVICE/operations     # toutes les opérations
curl -i $G/EBANK-SERVICE/accounts                                      # 401 : sans token
```

Eureka (http://localhost:8761) doit lister AUTH-SERVICE, CUSTOMER-SERVICE, EBANK-SERVICE, EBANK-BOT et GATEWAY-SERVICE. Swagger : http://localhost:8083/swagger-ui.html.

---

## Captures d'écran

> **Note :** l'interface utilisateur (UI) de ce projet a été réalisée avec l'aide d'un outil d'intelligence artificielle.

### Connexion

Page de connexion avec les comptes de démonstration pré-remplissables.

![Connexion](screenshots/new-login.png)

### Administrateur — Comptes bancaires

Tableau de bord : solde total, nombre de comptes par type, solde moyen, filtres Tous / Épargne / Courant, recherche et tableau de tous les comptes.

![Administrateur - Comptes](screenshots/new-admin-comptes.png)

### Administrateur — Clients

Fiches clients avec nombre de comptes et solde total, bouton « Nouveau client » (fiche + identifiants de connexion).

![Administrateur - Clients](screenshots/new-admin-clients.png)

### Administrateur — Opérations

Historique de toutes les opérations groupé par jour : total crédité et débité, filtres Crédits / Débits / Virements, recherche par libellé, client ou compte.

![Administrateur - Opérations](screenshots/new-admin-operation.png)

### Administrateur — Assistant IA

L'assistant (Spring AI + MCP) répond en interrogeant les micro-services.

![Administrateur - Assistant IA](screenshots/new-admin-aiassistant.png)

### Client — Mon espace

Solde total, entrées et sorties des 30 derniers jours, comptes du client et dernières opérations.

![Client - Mon espace](screenshots/new-client-dashboard.png)

### Client — Détail d'un compte et nouvelle opération

Carte du compte, formulaire Crédit / Débit / Virement réservé au titulaire, historique, informations et autres comptes.

![Client - Détail du compte](screenshots/new-client-account-info.png)

### Bot Telegram

<img src="screenshots/telegram-bot.png" alt="Bot Telegram" width="600"/>

### Bot Discord

![Bot Discord](screenshots/discord-bot.png)

---

## Structure du projet

```
ebank-ms-app/
├── discovery-service/      # Serveur Eureka
├── gateway-service/        # Spring Cloud Gateway
├── auth-service/           # Utilisateurs, rôles, tokens JWT
├── customer-service/       # Clients + serveur MCP
├── ebank-service/          # Comptes, opérations, Feign, Resilience4j + serveur MCP
├── ebank-bot/              # Agent Spring AI + client MCP + bots Telegram et Discord
├── angular-front/          # Front-end Angular (+ Dockerfile, nginx.conf)
│   └── src/app/
│       ├── login/              # Connexion
│       ├── accounts/           # Tableau de bord administrateur
│       ├── account-details/    # Détail d'un compte + formulaire d'opération
│       ├── customers/          # Clients, nouveau client, ouverture de compte
│       ├── operations/         # Toutes les opérations (admin)
│       ├── my-space/           # Espace client
│       ├── chat/               # Assistant IA
│       ├── shared/             # Avatar, liste d'opérations, pipe Markdown
│       ├── model/              # Interfaces TypeScript
│       └── services/           # Services HTTP, authentification, guards
├── docker/postgres/        # init.sql : création des 3 bases
├── guide/                  # Documentation pas à pas (ouvrir index.html)
├── screenshots/            # Captures d'écran
├── docker-compose.yml
├── .env.example
└── README.md
```

---

## Auteur

**Boussaid Mohamed Amine**
