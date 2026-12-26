import { Component, computed, effect, inject, OnDestroy } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from './services/auth.service';
import { NotificationService } from './services/notification.service';

interface NavItem {
  path: string;
  label: string;
  icon: string;
  badge?: () => number;
}

@Component({
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App implements OnDestroy {
  protected readonly auth = inject(AuthService);
  protected readonly notifications = inject(NotificationService);
  private timer?: ReturnType<typeof setInterval>;

  constructor() {
    // Badge « non lues » du client, rafraîchi toutes les 15 s
    effect(() => {
      clearInterval(this.timer);
      if (this.auth.isClient()) {
        this.notifications.refreshUnread();
        this.timer = setInterval(() => this.notifications.refreshUnread(), 15000);
      }
    });
  }

  ngOnDestroy() {
    clearInterval(this.timer);
  }

  /** Menu selon le rôle de l'utilisateur connecté. */
  protected readonly nav = computed<NavItem[]>(() =>
    this.auth.isConseiller()
      ? [
          { path: '/credit-requests', label: 'Demandes de crédit', icon: 'bi-cash-coin' },
          { path: '/accounts', label: 'Comptes', icon: 'bi-wallet2' },
          { path: '/customers', label: 'Clients', icon: 'bi-people' },
          { path: '/operations', label: 'Opérations', icon: 'bi-arrow-left-right' },
          { path: '/chat', label: 'Assistant IA', icon: 'bi-stars' },
        ]
      : [
          { path: '/me', label: 'Mon espace', icon: 'bi-house' },
          { path: '/credits', label: 'Mes crédits', icon: 'bi-cash-coin' },
          { path: '/notifications', label: 'Notifications', icon: 'bi-bell', badge: () => this.notifications.unread() },
        ],
  );

  protected readonly initials = computed(() => {
    const parts = this.auth.displayName().trim().split(/\s+/);
    return ((parts[0]?.[0] ?? '') + (parts[1]?.[0] ?? '')).toUpperCase() || '?';
  });
}
