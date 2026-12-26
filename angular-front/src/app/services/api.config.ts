import { isDevMode } from '@angular/core';

// - En développement (ng serve) : appel direct à la gateway sur le port 9999.
// - En production (image Docker) : URL relative "/api", que nginx relaie vers la gateway.
export const GATEWAY_URL = isDevMode() ? 'http://localhost:9999' : '/api';
export const EBANK_SERVICE_URL = `${GATEWAY_URL}/EBANK-SERVICE`;
export const CUSTOMER_SERVICE_URL = `${GATEWAY_URL}/CUSTOMER-SERVICE`;
export const EBANK_BOT_URL = `${GATEWAY_URL}/EBANK-BOT`;
export const CREDIT_SERVICE_URL = `${GATEWAY_URL}/CREDIT-SERVICE`;
export const NOTIFICATION_SERVICE_URL = `${GATEWAY_URL}/NOTIFICATION-SERVICE`;
export const REPORTING_SERVICE_URL = `${GATEWAY_URL}/REPORTING-SERVICE`;

// Keycloak (OpenID Connect) : le navigateur s'y connecte directement, sans passer par la gateway.
export const KEYCLOAK = {
  url: 'http://localhost:8180',
  realm: 'ebank',
  clientId: 'ebank-front',
};
