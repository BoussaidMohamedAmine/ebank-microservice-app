import { Routes } from '@angular/router';
import { authGuard, guestGuard, homeRedirect, roleGuard } from './services/auth.guards';

// Chaque page est chargée à la demande (loadComponent) : un client ne télécharge
// jamais le code des écrans du conseiller, et le chargement initial reste léger.
export const routes: Routes = [
  {
    path: 'login',
    loadComponent: () => import('./login/login').then((m) => m.Login),
    canActivate: [guestGuard],
    title: 'Connexion · E-Bank',
  },

  // Conseiller (consultation et traitement des demandes de crédit)
  {
    path: 'credit-requests',
    loadComponent: () => import('./credit-requests/credit-requests').then((m) => m.CreditRequests),
    canActivate: [roleGuard('CONSEILLER')],
    title: 'Demandes de crédit · E-Bank',
  },
  {
    path: 'accounts',
    loadComponent: () => import('./accounts/accounts').then((m) => m.Accounts),
    canActivate: [roleGuard('CONSEILLER')],
    title: 'Comptes · E-Bank',
  },
  {
    path: 'customers',
    loadComponent: () => import('./customers/customers').then((m) => m.Customers),
    canActivate: [roleGuard('CONSEILLER')],
    title: 'Clients · E-Bank',
  },
  {
    path: 'operations',
    loadComponent: () => import('./operations/operations').then((m) => m.Operations),
    canActivate: [roleGuard('CONSEILLER')],
    title: 'Opérations · E-Bank',
  },
  {
    path: 'chat',
    loadComponent: () => import('./chat/chat').then((m) => m.Chat),
    canActivate: [roleGuard('CONSEILLER')],
    title: 'Assistant IA · E-Bank',
  },

  // Client
  {
    path: 'me',
    loadComponent: () => import('./my-space/my-space').then((m) => m.MySpace),
    canActivate: [roleGuard('CLIENT')],
    title: 'Mon espace · E-Bank',
  },
  {
    path: 'credits',
    loadComponent: () => import('./my-credits/my-credits').then((m) => m.MyCredits),
    canActivate: [roleGuard('CLIENT')],
    title: 'Mes crédits · E-Bank',
  },
  {
    path: 'notifications',
    loadComponent: () => import('./notifications/notifications').then((m) => m.Notifications),
    canActivate: [roleGuard('CLIENT')],
    title: 'Notifications · E-Bank',
  },

  // Les deux rôles (le back-end vérifie qu'un client ne voit que ses propres comptes)
  {
    path: 'accounts/:id',
    loadComponent: () => import('./account-details/account-details').then((m) => m.AccountDetails),
    canActivate: [authGuard],
    title: 'Compte · E-Bank',
  },

  { path: '', pathMatch: 'full', canActivate: [homeRedirect], children: [] },
  { path: '**', redirectTo: '' },
];
