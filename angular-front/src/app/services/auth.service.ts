import { computed, Injectable, signal } from '@angular/core';
import Keycloak from 'keycloak-js';
import { AuthUser, Role } from '../model/account.model';
import { KEYCLOAK } from './api.config';

/**
 * Connexion avec Keycloak et OpenID Connect (flux "authorization code" + PKCE).
 *
 * - La page de connexion est celle de Keycloak : Angular ne voit jamais le mot de passe.
 * - Le token d'accès (JWT) contient les rôles du royaume (realm_access.roles : CLIENT ou CONSEILLER)
 *   et, pour un client, son customerId. Les droits sont de toute façon revérifiés côté serveur.
 * - Le token est rafraîchi automatiquement avant chaque appel d'API (voir l'intercepteur).
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly keycloak = new Keycloak({ url: KEYCLOAK.url, realm: KEYCLOAK.realm, clientId: KEYCLOAK.clientId });

  private readonly _user = signal<AuthUser | null>(null);
  /** Keycloak injoignable au démarrage : la page d'accueil l'affiche. */
  readonly unavailable = signal(false);
  /** Connecté à Keycloak, mais sans rôle E-Bank : pas de retour automatique vers la connexion (boucle sans fin). */
  readonly noRole = signal(false);

  readonly user = this._user.asReadonly();
  readonly isLoggedIn = computed(() => !!this._user());
  readonly isConseiller = computed(() => this._user()?.role === 'CONSEILLER');
  readonly isClient = computed(() => this._user()?.role === 'CLIENT');
  readonly isAdmin = computed(() => !!this._user()?.admin);
  readonly displayName = computed(() => this._user()?.fullName || this._user()?.username || '');

  /** Appelé au démarrage de l'application (provideAppInitializer). */
  async init(): Promise<void> {
    try {
      const authenticated = await this.keycloak.init({
        onLoad: 'check-sso',
        pkceMethod: 'S256',
        checkLoginIframe: false,
        silentCheckSsoRedirectUri: `${location.origin}/silent-check-sso.html`,
      });
      if (authenticated) this.refreshUser();
      this.keycloak.onTokenExpired = () => {
        this.keycloak.updateToken(30).catch(() => this.clear());
      };
      this.keycloak.onAuthRefreshSuccess = () => this.refreshUser();
      this.keycloak.onAuthLogout = () => this.clear();
    } catch {
      this.unavailable.set(true);
    }
  }

  /** Redirige vers la page de connexion Keycloak, puis revient sur l'application. */
  login(redirectPath = '/') {
    return this.keycloak.login({ redirectUri: `${location.origin}${redirectPath}` });
  }

  /** Comme login(), mais sans laisser /login dans l'historique : le bouton « Précédent » n'y revient pas. */
  async replaceWithLogin(redirectPath = '/') {
    location.replace(await this.keycloak.createLoginUrl({ redirectUri: `${location.origin}${redirectPath}` }));
  }

  logout() {
    this.clear();
    return this.keycloak.logout({ redirectUri: `${location.origin}/login` });
  }

  /** Token valide pour au moins 30 secondes (rafraîchi si besoin), ou null si non connecté. */
  async freshToken(): Promise<string | null> {
    if (!this.keycloak.authenticated) return null;
    try {
      await this.keycloak.updateToken(30);
      return this.keycloak.token ?? null;
    } catch {
      this.clear();
      return null;
    }
  }

  /** Page d'accueil selon le rôle. */
  homeUrl(): string {
    return this.isConseiller() ? '/credit-requests' : '/me';
  }

  private refreshUser() {
    const t = this.keycloak.tokenParsed as Record<string, any> | undefined;
    if (!t) return this.clear();
    const roles: string[] = t['realm_access']?.['roles'] ?? [];
    const role: Role | null = roles.includes('CONSEILLER') ? 'CONSEILLER' : roles.includes('CLIENT') ? 'CLIENT' : null;
    if (!role) {
      // Utilisateur Keycloak sans rôle E-Bank : on ne l'admet pas dans l'application
      this.clear();
      this.unavailable.set(false);
      this.noRole.set(true);
      return;
    }
    const customerId = t['customerId'] != null ? Number(t['customerId']) : null;
    this._user.set({
      id: 0,
      username: t['preferred_username'],
      role,
      admin: roles.includes('ADMIN'),
      customerId,
      fullName: t['name'] || t['preferred_username'],
    });
  }

  private clear() {
    this._user.set(null);
  }
}
