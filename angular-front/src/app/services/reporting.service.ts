import { inject, Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { AuditEntry, KafkaDashboardStats } from '../model/account.model';
import { REPORTING_SERVICE_URL } from './api.config';

/** Extensions : journal d'audit et tableau de bord construits à partir des événements Kafka. */
@Injectable({ providedIn: 'root' })
export class ReportingService {
  private http = inject(HttpClient);

  history(reference: string): Observable<AuditEntry[]> {
    return this.http.get<AuditEntry[]>(`${REPORTING_SERVICE_URL}/audit/${encodeURIComponent(reference.trim())}`);
  }

  kafkaStats(from?: string, to?: string): Observable<KafkaDashboardStats> {
    let p = new HttpParams();
    if (from) p = p.set('from', from);
    if (to) p = p.set('to', to);
    return this.http.get<KafkaDashboardStats>(`${REPORTING_SERVICE_URL}/dashboard/stats`, { params: p });
  }
}
