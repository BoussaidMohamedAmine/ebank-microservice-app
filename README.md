# E-Bank — Micro-services, Keycloak, Kafka, MCP et Angular

Application bancaire construite en **micro-services**. Elle gère des **clients**, leurs **comptes** et leurs **opérations**, et des **demandes de crédit**. Le client dépose une demande depuis **Angular** ou depuis **Telegram** : la conversation passe par un agent IA qui appelle un **outil MCP**. Le **conseiller** traite la demande et le client reçoit une **notification**. Les événements circulent sur **Kafka**. L'authentification est assurée par **Keycloak** (OpenID Connect et OAuth2).

> **Note :** l'interface utilisateur (UI) a été réalisée avec l'aide d'un outil d'intelligence artificielle.

> **Guide pas à pas :** ouvrez [`guide/index.html`](guide/index.html) dans un navigateur.

---

## Sommaire

- [Démonstration vidéo](#démonstration-vidéo)
- [Fonctionnalités](#fonctionnalités)
- [Démarrage rapide](#démarrage-rapide)
- [Comptes fournis](#comptes-fournis)
- [Architecture](#architecture)
- [Les micro-services](#les-micro-services)
- [Sécurité : Keycloak](#sécurité--keycloak)
- [Kafka : configuration et événements](#kafka--configuration-et-événements)
- [Dépôt d'une demande via Telegram (MCP)](#dépôt-dune-demande-via-telegram-mcp)
- [Extensions réalisées](#extensions-réalisées)
- [Scénarios de démonstration](#scénarios-de-démonstration)
- [Front-end Angular](#front-end-angular)
- [Lancer sans Docker](#lancer-sans-docker)
- [Captures d'écran](#captures-décran)
- [Structure du projet](#structure-du-projet)

---

## Démonstration vidéo

[![Regarder la démonstration d'E-Bank](screenshots/demo-ebank.jpg)](screenshots/demo-ebank.mp4)

*Cliquer sur l'image pour ouvrir la vidéo (5 min 17).*

---

## Fonctionnalités

| Rôle | Peut | Ne peut pas |
| ---- | ---- | ----------- |
| **Client** | Consulter ses comptes · faire ses opérations (crédit, débit, virement) · **déposer une demande de crédit** (Angular ou Telegram) · suivre **ses** demandes · lire ses **notifications** · lier son compte Telegram | Voir les demandes d'un autre client · accéder au tableau de bord · décider d'une demande |
| **Conseiller** | Consulter les clients, comptes et opérations · créer un client et son compte Keycloak · **voir et traiter les demandes de crédit** (acceptation ou refus avec motif, décision définitive) · **tableau de bord** · journal d'audit · assistant IA | Faire une opération sur le compte d'un client · déposer une demande de crédit |
| **Administrateur** | Tout ce que fait le conseiller · **supprimer un compte** au solde nul · **supprimer un client** sans compte ni demande de crédit en attente (fiche, accès Keycloak et liaison Telegram) | Supprimer un compte qui contient encore de l'argent |

Chaque demande de crédit reçoit une **référence** (`CR-2026-000001`) et le statut **« En attente »**. Elle est rattachée à l'**identité vérifiée** du client, quel que soit le canal.

---

## Démarrage rapide

Seul [Docker Desktop](https://www.docker.com/products/docker-desktop/) est nécessaire :

```bash
cp .env.example .env          # sous Windows : copy .env.example .env
docker compose up -d --build  # première fois : quelques minutes (build Maven + Angular)
docker compose ps             # attendre que tous les services soient « healthy »
```

| Service | URL |
| ------- | --- |
| **Application Angular** | http://localhost:8080 |
| Keycloak (console d'administration) | http://localhost:8180 (`admin` / `admin`) |
| Gateway | http://localhost:9999 |
| Eureka | http://localhost:8761 |
| Zipkin (traces) | http://localhost:9411 |
| Kafka (depuis la machine hôte) | `localhost:29092` |
| Kafka UI (optionnel) | http://localhost:8090, avec `docker compose --profile tools up -d` |
| PostgreSQL | `localhost:5432` (`ebank` / `ebank`) |

**Pour le canal Telegram**, renseignez dans `.env` le token du bot (créé avec [@BotFather](https://t.me/BotFather)) et son nom d'utilisateur, puis relancez le bot :

```bash
TELEGRAM_TOKEN=123456:ABC...
TELEGRAM_BOT_USERNAME=MonEbankBot
docker compose up -d ebank-bot credit-service
```

L'agent IA a besoin d'**Ollama** : `ollama pull granite4.1:8b` puis `ollama serve` (ou `docker compose --profile ollama up -d`).

---

## Comptes fournis

L'application démarre **sans aucun client ni compte bancaire**. Seuls les deux comptes du personnel sont créés, à l'import du royaume Keycloak `ebank` ([`docker/keycloak/ebank-realm.json`](docker/keycloak/ebank-realm.json)).

| Identifiant | Mot de passe | Rôle Keycloak |
| ----------- | ------------ | ------------- |
| `conseiller` | `conseiller123` | CONSEILLER |
| `admin` | `admin123` | CONSEILLER + ADMIN |

**Créer un client** : se connecter en `admin` ou `conseiller` → **Clients** → *Nouveau client* (nom, e-mail, identifiant et mot de passe), puis *Ouvrir un compte* avec un solde initial.

**Installation plus ancienne** : elle contient peut-être encore les clients de démonstration Mohammed, Amine et Yassine. Après `docker compose up -d --build`, lancer [`docker/nettoyage-demo/nettoyer.cmd`](docker/nettoyage-demo/nettoyer.cmd) (Windows) : il affiche ce qui serait effacé, puis demande confirmation. Les autres clients sont conservés. Pour effacer d'autres clients, quel que soit leur solde, lui donner leurs e-mails : `nettoyer.cmd client1@exemple.ma client2@exemple.ma`.

Console Keycloak : `admin` / `admin` (variables `KEYCLOAK_ADMIN` et `KEYCLOAK_ADMIN_PASSWORD`).

---

## Architecture

```mermaid
flowchart LR
    subgraph Clients
        NAV["Navigateur<br/>Angular (8080)"]
        TG["Telegram"]
    end

    KC["Keycloak (8180)<br/>royaume ebank<br/>rôles CLIENT / CONSEILLER / BOT"]

    subgraph Spring Cloud
        GW["gateway-service (9999)"]
        EU["discovery-service<br/>Eureka (8761)"]
    end

    subgraph Services
        CUS["customer-service (8082)"]
        EBK["ebank-service (8083)"]
        CRD["credit-service (8085)<br/>REST + serveur MCP<br/>outbox"]
        BOT["ebank-bot (8050)<br/>agent Spring AI<br/>client MCP"]
        NOT["notification-service (8086)"]
        REP["reporting-service (8087)<br/>audit + vue Kafka"]
    end

    K[("Kafka<br/>credit.requested<br/>credit.decided")]
    PG[("PostgreSQL<br/>une base par service")]
    ZK["Zipkin (9411)"]

    NAV -- "1. connexion OIDC<br/>(code + PKCE)" --> KC
    NAV -- "2. API + jeton Bearer" --> GW
    GW --> CUS & EBK & CRD & NOT & REP & BOT
    TG -- "messages" --> BOT
    BOT -- "jeton client_credentials<br/>(rôle BOT)" --> KC
    BOT -- "appel d'outil MCP<br/>submitCreditRequest" --> CRD
    CUS -- "API d'administration<br/>(création d'utilisateur)" --> KC
    CRD -- "publie après sauvegarde<br/>clé = référence" --> K
    K -- "credit.decided" --> NOT
    K -- "les deux topics" --> REP
    CRD & CUS & EBK & NOT & REP --> PG
    BOT & CRD -. traces .-> ZK
```

**Les deux chemins de dépôt** arrivent au même endpoint métier, `CreditService.submit` dans **credit-service**. Ce service valide la demande et lui attribue sa référence :

1. **Angular** : `POST /CREDIT-SERVICE/credits` avec le jeton Keycloak du client. L'identité vient du jeton (`customerId`).
2. **Telegram** : bot → agent IA → récapitulatif → bouton **Confirmer** → outil MCP `submitCreditRequest(chatId, montant, durée)`. L'identité vient de la **liaison** `chatId` ↔ client, créée au préalable depuis une session Angular authentifiée.

Le guide contient aussi un schéma détaillé (page *Architecture*) et le déroulé de chaque chemin.

---

## Les micro-services

| Service | Port | Base | Rôle |
| ------- | ---- | ---- | ---- |
| `discovery-service` | 8761 | — | Eureka |
| `gateway-service` | 9999 | — | Routes dynamiques `/{SERVICE}/**` depuis Eureka, CORS |
| `customer-service` | 8082 | `customer_db` | Clients, création de l'utilisateur Keycloak d'un client, serveur MCP |
| `ebank-service` | 8083 | `ebank_db` | Comptes et opérations, OpenFeign + Resilience4j, serveur MCP |
| **`credit-service`** | 8085 | `credit_db` | **Demandes de crédit**, décisions, statistiques, liaison Telegram, **serveur MCP**, **publication Kafka (outbox)** |
| **`notification-service`** | 8086 | `notification_db` | Consomme `credit.decided` et crée une notification par événement (idempotent) |
| **`reporting-service`** | 8087 | `reporting_db` | Extensions : journal d'audit et tableau de bord construits à partir de Kafka |
| `ebank-bot` | 8050 | — | Agent Spring AI (Ollama), bot Telegram, client MCP de credit-service |
| `keycloak` | 8180 | `keycloak_db` | Fournisseur d'identité (OIDC / OAuth2) |

### credit-service — API

| Méthode | Endpoint | Rôle | Description |
| ------- | -------- | ---- | ----------- |
| POST | `/credits` | CLIENT | Déposer `{amount, durationMonths}` → `201` avec la référence |
| GET | `/credits/me` | CLIENT | Mes demandes |
| GET | `/credits/{reference}` | CLIENT (la sienne) ou CONSEILLER | Une demande |
| GET | `/credits?status&channel&from&to` | CONSEILLER | Recherche filtrée |
| GET | `/credits/stats?from&to` | CONSEILLER | En attente, acceptées, refusées, délai moyen dépôt → décision |
| POST | `/credits/{reference}/decision` | CONSEILLER | `{decision: ACCEPTED/REJECTED, reason}`. Une demande déjà traitée renvoie `409` |
| GET | `/credits/{reference}/events` | CONSEILLER | Événements publiés pour la demande |
| POST | `/credits/events/{eventId}/replay` | CONSEILLER | Démo : republie le **même** événement |
| DELETE | `/credits/customers/{customerId}` | ADMIN | Appelé par customer-service avant de supprimer un client : `409` si une demande est en attente, sinon délie son Telegram |
| POST / GET / DELETE | `/telegram/link-code`, `/telegram/link` | CLIENT | Code de liaison Telegram (8 caractères, valable 10 min), état, suppression |
| — | `/mcp` | BOT ou CONSEILLER, selon l'outil | Serveur MCP (outils ci-dessous) |

Outils MCP du bot Telegram (rôle `BOT`) : `linkTelegramAccount`, `getTelegramIdentity`, `submitCreditRequest`, `listMyCreditRequests`. Tous reçoivent le `chatId`, que le serveur résout en client grâce à la table de liaison.

Outils MCP de l'assistant web (rôle `CONSEILLER`) : `searchCreditRequests` (toutes les demandes, ou par statut, canal ou client) et `getCreditRequest` (une référence). Consultation seulement.

Règles métier : montant de 1 000 à 2 000 000 MAD, durée de 6 à 360 mois. Le motif est obligatoire (3 à 500 caractères) et la décision est **définitive**, grâce à un contrôle d'état et à un verrou optimiste `@Version`.

---

## Sécurité : Keycloak

| Élément | Configuration |
| ------- | ------------- |
| Royaume | `ebank`, importé au démarrage (`--import-realm`) |
| Rôles | `CLIENT`, `CONSEILLER`, `ADMIN`, `BOT` (rôles de royaume). Le service `keycloak-config` ajoute `ADMIN` à un royaume déjà importé, sans toucher aux comptes |
| Client `ebank-front` | Public, *authorization code* + **PKCE S256** (Angular, `keycloak-js`) |
| Client `ebank-bot` | Confidentiel, *client credentials*, rôle `BOT`. C'est le seul autorisé à appeler `/mcp` de customer-service et d'ebank-service. Sur credit-service, `/mcp` accepte aussi un conseiller connecté, et chaque outil vérifie son rôle |
| Client `ebank-service` | Confidentiel, *client credentials* (appels Feign internes) |
| Client `customer-service` | Confidentiel. Son compte de service a les rôles `manage-users` et `view-users`, pour créer les utilisateurs « client » |
| Attribut `customerId` | Attribut d'utilisateur, copié dans le jeton par un *mapper* |

- **Angular** : la page de connexion est celle de Keycloak (`check-sso` + PKCE), aux couleurs d'E-Bank grâce au thème [`docker/keycloak-theme/ebank`](docker/keycloak-theme/ebank). Angular ne voit donc jamais le mot de passe. Le jeton est rafraîchi avant chaque appel par l'intercepteur.
- **Chaque micro-service** est un *resource server* OAuth2 (Spring Security). Il vérifie la signature du jeton par **JWKS**, son émetteur et son expiration. Il transforme `realm_access.roles` en autorités `ROLE_*`.
- **Les droits sont vérifiés côté serveur** : rôle par endpoint (`SecurityConfig`), puis appartenance de la donnée (`CurrentUser.checkCustomerAccess`). Un client qui demande la référence d'un autre client reçoit `403`. Les guards Angular ne servent qu'au confort.
- **Nouveau client** : le conseiller crée la fiche puis l'accès. customer-service appelle l'**API d'administration Keycloak** : il crée l'utilisateur, l'attribut `customerId` et le rôle `CLIENT`.
- **Suppression (rôle `ADMIN`)** : `DELETE /EBANK-SERVICE/accounts/{id}` et `DELETE /CUSTOMER-SERVICE/customers/{id}`. customer-service interroge ebank-service et credit-service (OpenFeign, jeton de l'administrateur) ; si l'un des deux ne répond pas, rien n'est supprimé. Les opérations et les demandes de crédit déjà traitées restent dans l'historique. Un client connecté au moment de sa suppression garde un jeton valable au plus 15 minutes.

---

## Kafka : configuration et événements

| Paramètre | Valeur |
| --------- | ------ |
| Broker | `apache/kafka:4.3.2` en mode **KRaft** (sans ZooKeeper), un nœud |
| Adresses | `kafka:9092` dans Docker, `localhost:29092` depuis la machine hôte |
| Topics | `credit.requested`, `credit.decided` : 3 partitions, créés par credit-service (`NewTopic`) |
| Clé du message | **la référence** de la demande, donc tous les événements d'une demande sont ordonnés sur la même partition |
| Producteur | `acks=all`, `enable.idempotence=true` |
| Consommateurs | `notification-service`, `audit-journal`, `dashboard-view` (un groupe chacun, `auto-offset-reset=earliest`) |

**Format d'un événement (JSON)** :

```json
{
  "eventId": "8f0c2a5e-…",          // identifiant unique
  "eventType": "CREDIT_DECIDED",    // ou CREDIT_REQUESTED
  "occurredAt": "2026-12-25T10:15:02Z",
  "reference": "CR-2026-000004",
  "customerId": 2, "customerName": "Amine",
  "amount": 50000, "durationMonths": 48, "channel": "TELEGRAM",
  "status": "ACCEPTED", "decisionReason": "Dossier complet", "decidedBy": "conseiller",
  "createdAt": "…", "decidedAt": "…"
}
```

**Publication après sauvegarde (transactional outbox).** La demande et l'événement sont enregistrés dans **la même transaction** : la demande dans `credit_request`, l'événement dans `outbox_event`. Un relais (`OutboxRelay`, toutes les secondes) envoie ensuite les événements non publiés à Kafka et les marque publiés. Un événement n'existe donc que si la demande a bien été sauvegardée, et il n'est pas perdu si Kafka est momentanément indisponible.

**Idempotence.** notification-service enregistre l'`eventId` avec une contrainte d'unicité. Un événement reçu deux fois (rejeu, redémarrage du consommateur…) ne crée **qu'une** notification. Les consommateurs de reporting-service font de même.

Voir les messages : Kafka UI (`--profile tools`), ou bien

```bash
docker compose exec kafka /opt/kafka/bin/kafka-console-consumer.sh \
  --bootstrap-server kafka:9092 --topic credit.decided --from-beginning --property print.key=true
```

---

## Dépôt d'une demande via Telegram (MCP)

1. **Liaison** : dans Angular (*Mes crédits* → *Telegram*), le client connecté génère un **code** valable 10 minutes. Il l'envoie au bot (`/start CODE`, ou bien le lien `t.me/<bot>?start=CODE`). Le bot appelle l'outil MCP `linkTelegramAccount` : credit-service rattache le `chatId` au client **du jeton Angular**.
2. **Conversation** : l'agent (Spring AI) recueille le **montant** et la **durée**, puis appelle l'outil **local** `prepareCreditRequest`. Celui-ci ne crée **rien**, il prépare seulement un brouillon en mémoire.
3. **Récapitulatif** : le bot affiche le récapitulatif avec deux boutons, **✅ Confirmer** et **✖ Annuler**.
4. **Confirmation explicite** : seul un clic sur *Confirmer*, ou le mot « confirmer », déclenche l'appel MCP `submitCreditRequest`. Le bot renvoie alors la **référence**.
5. **Échange interrompu** : sans confirmation, le brouillon expire au bout de 10 minutes et **rien n'est créé**. *Annuler* le supprime aussitôt.

Garanties : le `chatId` est passé à l'outil **par le code**, jamais choisi par le LLM. L'agent Telegram n'a accès à aucun outil d'administration. L'assistant web du conseiller, lui, peut **consulter** toutes les demandes : l'agent IA choisit l'outil MCP `searchCreditRequests` ou `getCreditRequest`, appelé avec le **jeton du conseiller connecté**. Chaque outil MCP vérifie son rôle : le bot Telegram (`BOT`) ne peut pas lire les demandes de tous les clients. Le résultat de l'outil est affiché tel quel, sans être réécrit par le modèle. Le bot n'accepte que les **conversations privées** : dans un groupe, le `chatId` est partagé par tous les membres.

---

## Extensions réalisées

Les quatre extensions proposées sont réalisées.

| Extension | Réalisation |
| --------- | ----------- |
| **Journal d'audit** | reporting-service (groupe `audit-journal`) enregistre chaque événement des deux topics, avec sa partition et son offset. Le conseiller consulte l'historique d'une référence dans le panneau de détail. Endpoint `GET /REPORTING-SERVICE/audit/{reference}` |
| **Tableau de bord alimenté par Kafka** | reporting-service (groupe `dashboard-view`) maintient une vue de lecture des demandes, construite uniquement à partir des événements. La carte « Suivi en temps réel » du tableau de bord la compare en direct aux chiffres de credit-service |
| **Suivi du statut sur Telegram (MCP)** | « Où en sont mes demandes ? » : l'agent appelle l'outil `listMyCreditRequests` (MCP `listMyCreditRequests`) et ne liste que les demandes du client lié |
| **Observabilité** | Micrometer Tracing + **Zipkin**. Le contexte de trace est propagé du bot à credit-service par l'en-tête de l'appel MCP. La publication Kafka, faite ensuite par le relais de l'outbox, forme une trace séparée. Si credit-service est arrêté, le bot répond par un message clair avec le **numéro d'incident** (traceId), retrouvable dans Zipkin |

---

## Scénarios de démonstration

Lancer la stack (`docker compose up -d --build`) puis ouvrir http://localhost:8080.

**Préparation** : en `conseiller` / `conseiller123` → **Clients** → *Nouveau client*, créer deux clients, Amine (identifiant `amine`, mot de passe `1234`) et Mohammed (`mohammed` / `1234`).

**1. Dépôt depuis Angular et depuis Telegram par le même client, puis traitement de la demande Telegram**
1. Se connecter en `amine` / `1234` → **Mes crédits** → montant 50 000, durée 48 mois → *Vérifier ma demande* → récapitulatif → **Confirmer le dépôt**. La référence s'affiche.
2. Dans la carte **Telegram** → *Lier mon Telegram* → envoyer `/start CODE` au bot.
3. Sur Telegram : « je veux un crédit de 80000 sur 60 mois » → récapitulatif → **✅ Confirmer**. Le bot renvoie la référence.
4. Les deux demandes apparaissent dans *Mes crédits*, avec les canaux Web et Telegram.
5. Se déconnecter, se connecter en `conseiller` / `conseiller123` → **Demandes de crédit** → cliquer la demande Telegram → saisir un motif → **Accepter**.
6. Client : **Notifications** affiche la décision et son motif, et le badge du menu s'incrémente. Sur Telegram : « où en sont mes demandes ? »

**2. Cloisonnement**
- Se connecter en `mohammed` / `1234` : *Mes crédits* ne montre **aucune** demande d'Amine. `GET /api/CREDIT-SERVICE/credits/CR-…` (référence d'Amine) renvoie **403**.
- Un client qui ouvre `/credit-requests` est renvoyé vers son espace. Côté API, `GET /credits/stats` et `POST /credits/{ref}/decision` renvoient **403** avec un jeton CLIENT.

**3. Dépôt Telegram interrompu**
- Sur Telegram, demander un crédit puis, au récapitulatif, **ne pas confirmer** (ou cliquer *Annuler*). La liste du conseiller et *Mes crédits* n'ont **aucune** nouvelle demande, et aucun événement `credit.requested` n'est publié.

**4. Consommateur arrêté**
```bash
docker compose stop notification-service
```
- Le conseiller décide une demande. L'événement attend dans Kafka.
```bash
docker compose start notification-service
```
- Au redémarrage, le consommateur reprend à son dernier offset validé. Le client voit la notification (rafraîchissement automatique toutes les 10 s).

**5. Rejeu du même événement, sans doublon**
- Conseiller → détail d'une demande traitée → *Événements publiés* → **Rejouer** sur `CREDIT_DECIDED`. Le même `eventId` est republié sur Kafka.
- Le client a **toujours une seule** notification. Le journal d'audit et la vue Kafka sont inchangés.

**6. Observabilité (extension)**
```bash
docker compose stop credit-service
```
- Sur Telegram, confirmer une demande. Le bot répond : « ⚠️ Le service de crédit est momentanément indisponible… Numéro d'incident : `<traceId>` ». La demande n'a **pas** été enregistrée.
- Si le service a reçu la demande mais répond trop tard (plus de 15 s), le bot ne peut pas savoir si elle est enregistrée : il invite le client à vérifier ses demandes avant de recommencer.
- Ouvrir Zipkin (http://localhost:9411) et rechercher le traceId : on voit le span `mcp submitCreditRequest` du bot, en erreur. Une fois le service relancé (`docker compose start credit-service`), un appel réussi montre la trace bot → credit-service. L'envoi vers Kafka est fait ensuite par le relais de l'outbox : il apparaît dans une trace séparée (`credit.requested send`).

**Vérifications en ligne de commande** (jeton obtenu directement auprès de Keycloak, avec le client `amine` créé en préparation) :

```bash
KC=http://localhost:8180/realms/ebank/protocol/openid-connect/token
tok() { curl -s $KC -d grant_type=password -d client_id=ebank-front -d username=$1 -d password=$2 | sed 's/.*"access_token":"\([^"]*\)".*/\1/'; }
AMINE=$(tok amine 1234); CONS=$(tok conseiller conseiller123)
G=http://localhost:8080/api/CREDIT-SERVICE

curl -s -X POST $G/credits -H "Authorization: Bearer $AMINE" -H "Content-Type: application/json" -d '{"amount":50000,"durationMonths":48}'
curl -s $G/credits/stats -H "Authorization: Bearer $CONS"
curl -s -o /dev/null -w "%{http_code}\n" $G/credits/stats -H "Authorization: Bearer $AMINE"   # 403
```

---

## Front-end Angular

| Route | Rôle | Description |
| ----- | ---- | ----------- |
| `/login` | public | Redirige vers le formulaire de connexion (nom d'utilisateur et mot de passe) servi par Keycloak |
| `/credit-requests` | CONSEILLER | **Tableau de bord** : en attente, acceptées, refusées, délai moyen ; filtre sur la période de dépôt ; vue Kafka ; liste filtrable (statut, canal) ; décision avec motif ; journal d'audit ; rejeu d'événement |
| `/accounts`, `/customers`, `/operations`, `/chat` | CONSEILLER | Comptes, clients (avec création de l'accès Keycloak), opérations, assistant IA ; boutons de suppression pour `ADMIN` |
| `/me` | CLIENT | Espace client |
| `/credits` | CLIENT | **Mes crédits** : dépôt en 3 étapes (saisie → confirmation → référence), liaison Telegram, suivi de ses demandes |
| `/notifications` | CLIENT | Notifications de décision (badge « non lues » dans le menu) |
| `/accounts/:id` | les deux | Détail d'un compte ; opérations pour le client titulaire |

---

## Lancer sans Docker

Sans Docker, il faut quand même un Keycloak (`docker compose up -d keycloak keycloak-config postgres db-init`) et un Kafka (`docker compose up -d kafka`), joignables sur `localhost:8180` et `localhost:29092`. Les services utilisent alors H2 en mémoire.

```powershell
cd discovery-service;    .\mvnw.cmd spring-boot:run   # :8761
cd customer-service;     .\mvnw.cmd spring-boot:run   # :8082
cd ebank-service;        .\mvnw.cmd spring-boot:run   # :8083
cd credit-service;       .\mvnw.cmd spring-boot:run   # :8085
cd notification-service; .\mvnw.cmd spring-boot:run   # :8086
cd reporting-service;    .\mvnw.cmd spring-boot:run   # :8087
cd ebank-bot;            .\mvnw.cmd spring-boot:run   # :8050
cd gateway-service;      .\mvnw.cmd spring-boot:run   # :9999
cd angular-front; npm install; npm start              # :4200
```

---

## Captures d'écran

> **Note :** l'interface utilisateur (UI) de ce projet a été réalisée avec l'aide d'un outil d'intelligence artificielle.

### Connexion
![Connexion](screenshots/new-login.png)

> La capture du dépôt via Telegram (`telegram-credit.png`) reste à placer dans `screenshots/`.

### Conseiller — Demandes de crédit (tableau de bord)
![Conseiller - Demandes de crédit](screenshots/credit-dashboard.png)

### Client — Mes crédits (dépôt et liaison Telegram)
![Client - Mes crédits](screenshots/client-credits.png)

### Client — Notifications
![Client - Notifications](screenshots/client-notifications.png)

### Dépôt via Telegram
<img src="screenshots/telegram-credit.png" alt="Dépôt via Telegram" width="600"/>

### Conseiller — Comptes, clients, opérations, assistant IA
![Comptes](screenshots/new-admin-comptes.png)
![Clients](screenshots/new-admin-clients.png)
![Opérations](screenshots/new-admin-operation.png)
![Assistant IA](screenshots/new-admin-aiassistant.png)

### Client — Mon espace et détail d'un compte
![Mon espace](screenshots/new-client-dashboard.png)
![Détail du compte](screenshots/new-client-account-info.png)

---

## Structure du projet

```
ebank-ms-app/
├── discovery-service/      # Eureka
├── gateway-service/        # Spring Cloud Gateway
├── customer-service/       # Clients + création des utilisateurs Keycloak + MCP
├── ebank-service/          # Comptes et opérations + MCP
├── credit-service/         # Demandes de crédit, outbox Kafka, liaison Telegram, serveur MCP
├── notification-service/   # Consommateur credit.decided → notifications
├── reporting-service/      # Journal d'audit + tableau de bord alimenté par Kafka
├── ebank-bot/              # Agent Spring AI, bot Telegram, client MCP
├── angular-front/          # Angular 22 (keycloak-js) + nginx
├── docker/
│   ├── postgres/init.sql   # Une base par service
│   ├── keycloak/ebank-realm.json  # Royaume, rôles, clients, utilisateurs de démo
│   └── keycloak-theme/ebank/      # Page de connexion aux couleurs d'E-Bank
├── guide/                  # Documentation pas à pas
├── screenshots/
├── docker-compose.yml
└── .env.example
```

---

## Auteur

**Boussaid Mohamed Amine**
