import { inject, Injectable, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import { AppNotification } from '../model/account.model';
import { NOTIFICATION_SERVICE_URL } from './api.config';

@Injectable({ providedIn: 'root' })
export class NotificationService {
  private http = inject(HttpClient);

  /** Nombre de notifications non lues (badge de la barre latérale). */
  readonly unread = signal(0);

  mine(): Observable<AppNotification[]> {
    return this.http.get<AppNotification[]>(`${NOTIFICATION_SERVICE_URL}/notifications/me`).pipe(
      tap((list) => this.unread.set(list.filter((n) => !n.read).length)),
    );
  }

  refreshUnread() {
    this.http
      .get<{ unread: number }>(`${NOTIFICATION_SERVICE_URL}/notifications/me/unread-count`)
      .subscribe({ next: (r) => this.unread.set(r.unread), error: () => {} });
  }

  markRead(id: number): Observable<AppNotification> {
    return this.http.post<AppNotification>(`${NOTIFICATION_SERVICE_URL}/notifications/${id}/read`, {}).pipe(
      tap(() => this.unread.update((n) => Math.max(0, n - 1))),
    );
  }

  markAllRead(): Observable<unknown> {
    return this.http.post(`${NOTIFICATION_SERVICE_URL}/notifications/me/read-all`, {}).pipe(tap(() => this.unread.set(0)));
  }
}
