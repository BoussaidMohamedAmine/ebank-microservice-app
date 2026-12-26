import { Component, inject, OnDestroy, OnInit, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { AppNotification } from '../model/account.model';
import { NotificationService } from '../services/notification.service';
import { errorMessage } from '../shared/account-type';

/**
 * Notifications du client : créées par notification-service à la réception
 * d'un événement « credit.decided » publié sur Kafka.
 */
@Component({
  selector: 'app-notifications',
  imports: [DatePipe, RouterLink],
  templateUrl: './notifications.html',
  styleUrl: './notifications.css',
})
export class Notifications implements OnInit, OnDestroy {
  protected readonly notifications = inject(NotificationService);

  list = signal<AppNotification[]>([]);
  loading = signal(true);
  error = signal('');
  private timer?: ReturnType<typeof setInterval>;

  ngOnInit() {
    this.load();
    // La notification arrive de façon asynchrone (Kafka) : on rafraîchit régulièrement
    this.timer = setInterval(() => this.load(true), 10000);
  }

  ngOnDestroy() {
    clearInterval(this.timer);
  }

  load(silent = false) {
    if (!silent) this.loading.set(true);
    this.notifications.mine().subscribe({
      next: (l) => {
        this.list.set(l);
        this.loading.set(false);
        this.error.set('');
      },
      error: (e) => {
        this.loading.set(false);
        if (!silent) this.error.set(errorMessage(e));
      },
    });
  }

  read(n: AppNotification) {
    if (n.read) return;
    this.notifications.markRead(n.id).subscribe(() => this.list.update((l) => l.map((x) => (x.id === n.id ? { ...x, read: true } : x))));
  }

  readAll() {
    this.notifications.markAllRead().subscribe(() => this.list.update((l) => l.map((x) => ({ ...x, read: true }))));
  }
}
