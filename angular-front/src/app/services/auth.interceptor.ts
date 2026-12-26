import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, from, switchMap, throwError } from 'rxjs';
import { AuthService } from './auth.service';
import { GATEWAY_URL } from './api.config';

/**
 * Ajoute "Authorization: Bearer <token Keycloak>" aux appels vers la gateway.
 * Le token est rafraîchi juste avant l'appel s'il expire bientôt.
 * Une réponse 401 (session expirée) renvoie vers la connexion Keycloak.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  if (!req.url.startsWith(GATEWAY_URL)) return next(req);

  return from(auth.freshToken()).pipe(
    switchMap((token) => next(token ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req)),
    catchError((err: unknown) => {
      if (err instanceof HttpErrorResponse && err.status === 401 && auth.isLoggedIn()) {
        auth.login(location.pathname);
      }
      return throwError(() => err);
    }),
  );
};
