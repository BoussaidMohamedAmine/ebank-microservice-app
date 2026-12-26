-- Exécuté une seule fois, à la création du volume PostgreSQL (le service db-init
-- de docker-compose crée aussi les bases manquantes sur un volume existant).
-- Une base par micro-service (principe "database per service") + celle de Keycloak.
CREATE DATABASE customer_db;
CREATE DATABASE ebank_db;
CREATE DATABASE credit_db;
CREATE DATABASE notification_db;
CREATE DATABASE reporting_db;
CREATE DATABASE keycloak_db;
