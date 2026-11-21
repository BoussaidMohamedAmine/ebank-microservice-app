# E-Bank — Architecture Micro-services avec Spring Cloud, Spring AI, MCP et Angular

Application bancaire construite en **micro-services**. Elle gère des **clients** et leurs **comptes bancaires**, et propose un **assistant conversationnel (IA)**. Cet assistant interroge les micro-services via le protocole **MCP (Model Context Protocol)**. On peut lui parler depuis une interface **Angular**, sur **Telegram** ou sur **Discord**.

> **Guide complet pas à pas :** ouvrez [`guide/index.html`](guide/index.html) dans un navigateur. Il couvre l'architecture, toutes les dépendances, le code de chaque service, le front Angular, Docker et le dépannage.

---

## Sommaire

- [Architecture](#architecture)
- [Technologies](#technologies)
- [Les micro-services](#les-micro-services)
- [Front-end Angular](#front-end-angular)
- [Lancer avec Docker (recommandé)](#lancer-avec-docker-recommandé)
- [Lancer le projet sans Docker](#lancer-le-projet)
- [Captures d'écran](#captures-décran)
- [Structure du projet](#structure-du-projet)

---

## Architecture

```
                         ┌──────────────────────┐
                         │  discovery-service   │
                         │   Eureka  (8761)     │
                         └──────────▲───────────┘
                                    │ enregistrement / découverte
        ┌───────────────┬───────────┼───────────────┬──────────────────┐
        │               │           │               │                  │
┌───────┴──────┐ ┌──────┴───────┐ ┌─┴─────────────┐ ┌┴─────────────────┐
│ angular-front│ │gateway-service│ │customer-service│ │  ebank-service   │
│   (4200)     │─▶│ Spring Cloud │─▶│    (8082)     │◀─│     (8083)       │
└──────────────┘ │ Gateway(9999)│ │ H2 · MCP server│ │ H2 · Feign ·     │
                 └──────┬───────┘ └───────▲────────┘ │ Resilience4j ·   │
                        │                 │          │ MCP server       │
                        │                 │ MCP      └────────▲─────────┘
                        │         ┌───────┴──────────┐        │ MCP
                        └────────▶│    ebank-bot     │────────┘
                                  │ Spring AI (8050) │
                                  │ Ollama / OpenAI  │
                                  │ Telegram·Discord │
                                  └──────────────────┘
```

- Le **front Angular** passe toujours par la **gateway** (`http://localhost:9999/<NOM-SERVICE>/...`).
- La **gateway** trouve les services dans **Eureka** et crée les routes automatiquement (`DiscoveryClientRouteDefinitionLocator`).
- **ebank-service** appelle **customer-service** avec **OpenFeign**. Un **circuit breaker** (Resilience4j) renvoie un client par défaut si customer-service ne répond pas.
- **customer-service** et **ebank-service** sont aussi des **serveurs MCP** : leurs méthodes annotées `@McpTool` deviennent des outils que l'IA peut appeler.
- **ebank-bot** est un **client MCP**. L'agent Spring AI choisit tout seul les outils à appeler pour répondre à la question de l'utilisateur.

---

## Technologies

| Couche            | Technologies                                                                                             |
| ----------------- | -------------------------------------------------------------------------------------------------------- |
| Back-end          | Java 21, Spring Boot 4.1.1, Spring Data JPA, H2, Lombok                                                  |
| Micro-services    | Spring Cloud 2025.1.3 : Eureka, Gateway (WebFlux), OpenFeign, Circuit Breaker Resilience4j               |
| IA                | Spring AI 2.0.1, MCP Server / MCP Client (streamable HTTP), Ollama (`granite4.1:8b`) ou OpenAI / Groq    |
| Bots              | Telegram (`telegrambots-spring-boot-starter`), Discord (`spring-boot-starter-discord` / JDA)             |
| Documentation API | springdoc-openapi (Swagger UI)                                                                           |
| Front-end         | Angular 22 (standalone components, control flow `@if/@for`, signals), Bootstrap 5, Bootstrap Icons, RxJS |

---

## Les micro-services

### 1. `discovery-service` — port 8761

Serveur **Eureka** (`@EnableEurekaServer`). Tous les autres services s'y enregistrent.

### 2. `gateway-service` — port 9999

**Spring Cloud Gateway**. Les routes sont créées dynamiquement à partir d'Eureka, au format `/{SERVICE-ID}/**` :

- `http://localhost:9999/CUSTOMER-SERVICE/customers`
- `http://localhost:9999/EBANK-SERVICE/accounts`
- `http://localhost:9999/EBANK-BOT/chat?query=...`

Le **CORS** global est configuré dans `application.yaml` pour que le front Angular puisse appeler la gateway.

### 3. `customer-service` — port 8082

Gère les clients (`id`, `name`, `email`). Trois clients sont créés au démarrage : Mohammed, Amine et Yassine.

| Méthode | Endpoint          | Description          |
| ------- | ----------------- | -------------------- |
| GET     | `/customers`      | Liste des clients    |
| GET     | `/customers/{id}` | Un client par son id |
| POST    | `/customers`      | Créer un client      |

Outils MCP exposés : `getAllCustomers`, `getCustomerById`, `saveCustomer`.

### 4. `ebank-service` — port 8083

Gère les comptes bancaires (`id` UUID, `balance`, `createdAt`, `type`, `customerId`). Au démarrage, 4 comptes sont créés pour chacun des 3 clients.

| Méthode | Endpoint                  | Description                                       |
| ------- | ------------------------- | ------------------------------------------------- |
| GET     | `/accounts`               | Liste des comptes                                 |
| GET     | `/accounts/{id}`          | Un compte, avec son client récupéré via Feign     |
| GET     | `/accounts/customer/{id}` | Les comptes d'un client                           |
| POST    | `/accounts`               | Créer un compte (`balance`, `type`, `customerId`) |

**Opérations** (entité `AccountOperation` : type `CREDIT`/`DEBIT`, montant, libellé, solde après, compte lié pour un virement) :

| Méthode | Endpoint                   | Rôle             | Description                                                     |
| ------- | -------------------------- | ---------------- | --------------------------------------------------------------- |
| POST    | `/accounts/{id}/credit`    | CLIENT titulaire | Créditer son compte `{amount, description}`                     |
| POST    | `/accounts/{id}/debit`     | CLIENT titulaire | Débiter son compte (400 « Solde insuffisant » si besoin)         |
| POST    | `/accounts/transfer`       | CLIENT titulaire | Virement depuis son compte vers n’importe quel compte `{fromAccountId, toAccountId, amount, description}` |
| GET     | `/accounts/{id}/operations`| ADMIN ou titulaire | Historique d'un compte                                        |
| GET     | `/operations`              | ADMIN            | Toutes les opérations                                           |
| GET     | `/me/accounts`, `/me/operations` | CLIENT     | Comptes et opérations du client connecté                        |

- **OpenFeign** : `CustomerRestClient` appelle `customer-service` par son nom dans Eureka, en relayant le token de l'utilisateur (ou un token de service court pour les appels internes).
- **Resilience4j** : si `customer-service` est indisponible, la méthode `getDefaultCustomer` renvoie un client par défaut.
- **Erreurs** : réponses JSON `{status, message}` (404 compte introuvable, 400 solde insuffisant / montant invalide, 403 accès refusé).

### 5. `ebank-bot` — port 8050

Agent conversationnel **Spring AI** (`EbankAiAgent`) :

- **ChatClient**, avec un _system prompt_ qui oblige le modèle à toujours utiliser les outils et à ne jamais inventer d'identifiant ;
- une **mémoire de conversation** (`MessageChatMemoryAdvisor`), séparée pour chaque canal (REST, Telegram ou Discord) ;
- des **outils MCP** fournis par `customer-service` et `ebank-service`.

Canaux disponibles :

| Canal                                   | Activation                                                                    |
| --------------------------------------- | ----------------------------------------------------------------------------- |
| REST `GET /chat?query=...` (texte brut) | toujours actif, utilisé par le front Angular                                  |
| Telegram                                | si la variable `TELEGRAM_TOKEN` est définie (le bot accepte aussi les images) |
| Discord                                 | avec le profil Spring `discord` et la variable `DISCORD_TOKEN`                |

Modèle LLM : par défaut **Ollama en local** (`granite4.1:8b`). Une configuration **Groq / OpenAI** est disponible en commentaire dans `application.properties`. L'endpoint `/chat` est réservé aux administrateurs.

### 6. `auth-service` — port 8084

Authentification et rôles. Les utilisateurs sont stockés en base (mot de passe haché avec **BCrypt**) ; la connexion renvoie un **token JWT** signé (HS256) qui contient le rôle (`ADMIN` ou `CLIENT`) et, pour un client, son `customerId`.

| Méthode | Endpoint       | Rôle    | Description                                              |
| ------- | -------------- | ------- | -------------------------------------------------------- |
| POST    | `/auth/login`  | public  | `{username, password}` → `{accessToken, user}`           |
| GET     | `/auth/me`     | connecté | Utilisateur du token                                    |
| GET     | `/auth/users`  | ADMIN   | Liste des comptes de connexion                           |
| POST    | `/auth/users`  | ADMIN   | Créer les identifiants d'un client (`customerId`)        |

Les autres services sont des **resource servers** : ils vérifient la signature du token avec le même secret (`JWT_SECRET`) et appliquent les règles d'accès. **L’administrateur consulte** (clients, comptes, opérations) sans jamais faire d’opération ; **seul le client** crédite, débite ou fait un virement, et uniquement depuis **ses** comptes. Un client ne peut lire que ses propres données (vérifié côté serveur). La déconnexion supprime le token côté navigateur (JWT sans état).

**Comptes de démonstration :**

| Identifiant | Mot de passe | Rôle |
| ----------- | ------------ | ---- |
| `admin` | `admin123` | Administrateur |
| `mohammed` / `amine` / `yassine` | `1234` | Clients 1 / 2 / 3 |

### Base de données

- **Docker** : PostgreSQL 17, une base par service (`customer_db`, `ebank_db`, `auth_db`, créées par `docker/postgres/init.sql`). Les données sont conservées dans le volume `pgdata` ; les données de démo ne sont créées que si les tables sont vides.
- **Sans Docker** : chaque service retombe automatiquement sur **H2 en mémoire** (`spring.datasource.url=${DB_URL:jdbc:h2:mem:...}`).
- Interface web : `docker compose --profile tools up -d` puis **pgAdmin** sur http://localhost:5050 (`admin@ebank.ma` / `admin`).

---

## Front-end Angular

Le dossier `angular-front/` contient une application Angular 22 en _standalone components_.

| Route           | Rôle         | Description                                                                         |
| --------------- | ------------ | ----------------------------------------------------------------------------------- |
| `/login`        | public       | Connexion (comptes de démo pré-remplissables)                                       |
| `/accounts`     | ADMIN        | Tableau de bord : indicateurs, tableau des comptes, dernières opérations            |
| `/customers`    | ADMIN        | Clients, formulaire **Nouveau client** (fiche + identifiants), ouverture de compte  |
| `/operations`   | ADMIN        | Toutes les opérations : indicateurs, filtres crédit / débit / virement, recherche   |
| `/chat`         | ADMIN        | Assistant IA (`ebank-bot`)                                                          |
| `/me`           | CLIENT       | Espace client : solde total, ses comptes, ses dernières opérations                  |
| `/accounts/:id` | les deux     | Détail d'un compte + historique ; formulaire crédit / débit / virement pour le client titulaire (consultation pour l’admin) |

- **Authentification** : `AuthService` (token dans le `localStorage`), intercepteur qui ajoute `Authorization: Bearer …`, guards par rôle (`roleGuard('ADMIN')`), déconnexion automatique si le token expire.
- **Services** : `AccountService`, `CustomerService`, `OperationService`, `ChatService`, `AuthService`. Les URLs de la gateway sont définies dans `services/api.config.ts`.
- **Pages chargées à la demande** (`loadComponent`) : un client ne télécharge jamais le code des écrans d'administration.

---

## Lancer avec Docker (recommandé)

Toute l'application (6 micro-services, PostgreSQL et le front) démarre avec **une seule commande**. Il suffit d'avoir [Docker Desktop](https://www.docker.com/products/docker-desktop/) ; ni Java, ni Maven, ni Node ne sont nécessaires sur la machine.

```bash
cp .env.example .env          # sous Windows : copy .env.example .env
docker compose up -d --build
```

Le premier build prend quelques minutes, le temps de télécharger les dépendances Maven et npm. Les builds suivants utilisent le cache.

| Service | URL |
|---------|-----|
| **Front Angular** | http://localhost:8080 (`admin` / `admin123` ou `amine` / `1234`) |
| Gateway | http://localhost:9999 |
| Eureka | http://localhost:8761 |
| PostgreSQL | `localhost:5432` (`ebank` / `ebank`) |
| customer-service / ebank-service / auth-service / ebank-bot | ports 8082 / 8083 / 8084 / 8050 |

**Fonctionnement :**
- Chaque service a un `Dockerfile` en plusieurs étapes : build Maven, puis image légère `eclipse-temurin:21-jre-alpine`, lancée avec un utilisateur non-root.
- Le front est compilé avec Node puis servi par **nginx**. nginx relaie `/api/*` vers la gateway : le navigateur ne parle qu'à une seule origine, il n'y a donc pas de CORS ni d'URL `localhost` en dur.
- Le code ne change pas : `docker-compose.yml` surcharge la configuration avec des variables d'environnement. L'URL d'Eureka, les URLs des serveurs MCP et l'URL d'Ollama pointent vers les noms des conteneurs.
- Des **healthchecks** (`/actuator/health`) imposent l'ordre de démarrage : Eureka, puis customer-service, ebank-service, ebank-bot et la gateway, puis le front.

**LLM (Ollama) :** par défaut, le bot utilise l'Ollama installé sur ta machine (`host.docker.internal:11434`). Pour faire tourner Ollama dans Docker :
```bash
docker compose --profile ollama up -d
docker compose exec ollama ollama pull granite4.1:8b
# puis dans .env : OLLAMA_BASE_URL=http://ollama:11434  et  docker compose up -d ebank-bot
```

**Bots Telegram / Discord :** renseigne `TELEGRAM_TOKEN`, `DISCORD_TOKEN` et `BOT_PROFILES=discord` dans `.env`, puis lance `docker compose up -d ebank-bot`.

**Commandes utiles :**
```bash
docker compose ps                    # état et santé des conteneurs
docker compose logs -f ebank-bot     # logs d'un service
docker compose up -d --build ebank-service   # reconstruire un seul service
docker compose down                  # tout arrêter
```

---

## Lancer le projet

### Prérequis

- **JDK 21**
- **Node.js** et **npm** (pour Angular)
- **Ollama** avec le modèle utilisé par le bot :
  ```bash
  ollama pull granite4.1:8b
  ollama serve
  ```

### Démarrage du back-end (dans cet ordre)

Chaque service est un projet Maven indépendant. Ouvre un terminal par service :

```powershell
cd discovery-service; .\mvnw.cmd spring-boot:run   # 1. Eureka         :8761
cd customer-service;  .\mvnw.cmd spring-boot:run   # 2. Clients        :8082
cd ebank-service;     .\mvnw.cmd spring-boot:run   # 3. Comptes        :8083
cd auth-service;      .\mvnw.cmd spring-boot:run   # 4. Authentification :8084
cd ebank-bot;         .\mvnw.cmd spring-boot:run   # 5. Chatbot IA     :8050
cd gateway-service;   .\mvnw.cmd spring-boot:run   # 6. Gateway        :9999
```

Pour activer les bots Telegram et Discord :

```powershell
$env:TELEGRAM_TOKEN="<token>"; $env:DISCORD_TOKEN="<token>"
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=discord"
```

> Sous Linux ou macOS, utilise `./mvnw spring-boot:run`.

### Démarrage du front-end

```bash
cd angular-front
npm install
npm start
```

Ouvre ensuite **http://localhost:4200**.

### Vérification

| URL                                                              | Ce que tu dois voir                                      |
| ---------------------------------------------------------------- | -------------------------------------------------------- |
| http://localhost:8761                                            | Le tableau de bord Eureka, avec les services enregistrés |
| http://localhost:9999/CUSTOMER-SERVICE/customers                 | La liste des clients via la gateway                      |
| http://localhost:9999/EBANK-SERVICE/accounts                     | La liste des comptes via la gateway                      |
| http://localhost:9999/EBANK-BOT/chat?query=liste%20des%20clients | Une réponse de l'assistant IA                            |
| http://localhost:8083/swagger-ui.html                            | La documentation Swagger de ebank-service                |

---

## Captures d'écran

### Front Angular — Liste des comptes

![Liste des comptes](screenshots/angular-accounts.png)

### Front Angular — Clients

![Clients](screenshots/angular-customers.png)

### Front Angular — Chatbot IA

![Chatbot Angular](screenshots/angular-chatbot.png)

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
├── customer-service/       # Gestion des clients + serveur MCP
├── ebank-service/          # Gestion des comptes + Feign + Resilience4j + serveur MCP
├── ebank-bot/              # Agent Spring AI + client MCP + bots Telegram et Discord
├── angular-front/          # Front-end Angular
│   └── src/app/
│       ├── accounts/           # Liste des comptes
│       ├── account-details/    # Détail d'un compte
│       ├── customers/          # Clients et leurs comptes
│       ├── chat/               # Chatbot
│       ├── model/              # Interfaces TypeScript
│       └── services/           # Services HTTP
└── screenshots/            # Captures d'écran
```

---
