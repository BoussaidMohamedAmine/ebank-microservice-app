import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { Role } from '../model/account.model';
import { AuthService } from './auth.service';

/** Utilisateur connecté (n'importe quel rôle). */
export const authGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  return auth.isLoggedIn() ? true : router.createUrlTree(['/login'], { queryParams: { redirect: state.url } });
};

/** Utilisateur connecté avec un rôle précis ; sinon renvoi vers sa page d'accueil. */
export function roleGuard(role: Role): CanActivateFn {
  return (_route, state) => {
    const auth = inject(AuthService);
    const router = inject(Router);
    if (!auth.isLoggedIn()) return router.createUrlTree(['/login'], { queryParams: { redirect: state.url } });
    return auth.user()?.role === role ? true : router.parseUrl(auth.homeUrl());
  };
}

/** Page de connexion : inutile si l'on est déjà connecté. */
export const guestGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  return auth.isLoggedIn() ? inject(Router).parseUrl(auth.homeUrl()) : true;
};

/** Route "/" : redirige vers l'accueil du rôle, ou vers la connexion. */
export const homeRedirect: CanActivateFn = () => {
  const auth = inject(AuthService);
  return inject(Router).parseUrl(auth.isLoggedIn() ? auth.homeUrl() : '/login');
};
