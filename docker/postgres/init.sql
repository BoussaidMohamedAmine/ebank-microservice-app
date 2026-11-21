-- Exécuté une seule fois, à la création du volume PostgreSQL.
-- Une base par micro-service (principe "database per service").
CREATE DATABASE customer_db;
CREATE DATABASE ebank_db;
CREATE DATABASE auth_db;
