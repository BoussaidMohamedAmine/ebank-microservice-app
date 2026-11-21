import { isDevMode } from '@angular/core';

// - En développement (ng serve) : appel direct à la gateway sur le port 9999.
// - En production (image Docker) : URL relative "/api", que nginx relaie vers la gateway.
export const GATEWAY_URL = isDevMode() ? 'http://localhost:9999' : '/api';
export const EBANK_SERVICE_URL = `${GATEWAY_URL}/EBANK-SERVICE`;
export const CUSTOMER_SERVICE_URL = `${GATEWAY_URL}/CUSTOMER-SERVICE`;
export const EBANK_BOT_URL = `${GATEWAY_URL}/EBANK-BOT`;
export const AUTH_SERVICE_URL = `${GATEWAY_URL}/AUTH-SERVICE`;
