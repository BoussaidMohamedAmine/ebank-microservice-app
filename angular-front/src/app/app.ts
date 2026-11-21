import { Component, computed, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from './services/auth.service';

interface NavItem {
  path: string;
  label: string;
  icon: string;
}

@Component({
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App {
  protected readonly auth = inject(AuthService);

  /** Menu selon le rôle de l'utilisateur connecté. */
  protected readonly nav = computed<NavItem[]>(() =>
    this.auth.isAdmin()
      ? [
          { path: '/accounts', label: 'Comptes', icon: 'bi-wallet2' },
          { path: '/customers', label: 'Clients', icon: 'bi-people' },
          { path: '/operations', label: 'Opérations', icon: 'bi-arrow-left-right' },
          { path: '/chat', label: 'Assistant IA', icon: 'bi-stars' },
        ]
      : [{ path: '/me', label: 'Mon espace', icon: 'bi-house' }],
  );

  protected readonly initials = computed(() => {
    const parts = this.auth.displayName().trim().split(/\s+/);
    return ((parts[0]?.[0] ?? '') + (parts[1]?.[0] ?? '')).toUpperCase() || '?';
  });
}
