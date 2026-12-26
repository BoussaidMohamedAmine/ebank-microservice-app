import { inject, Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
  CreditChannel,
  CreditEventInfo,
  CreditRequest,
  CreditStats,
  CreditStatus,
  TelegramLinkCode,
  TelegramLinkStatus,
} from '../model/account.model';
import { CREDIT_SERVICE_URL } from './api.config';

export interface CreditFilter {
  status?: CreditStatus | '';
  channel?: CreditChannel | '';
  from?: string; // yyyy-MM-dd
  to?: string;
}

@Injectable({ providedIn: 'root' })
export class CreditService {
  private http = inject(HttpClient);

  // ---- Client
  submit(amount: number, durationMonths: number): Observable<CreditRequest> {
    return this.http.post<CreditRequest>(`${CREDIT_SERVICE_URL}/credits`, { amount, durationMonths });
  }

  mine(): Observable<CreditRequest[]> {
    return this.http.get<CreditRequest[]>(`${CREDIT_SERVICE_URL}/credits/me`);
  }

  newTelegramCode(): Observable<TelegramLinkCode> {
    return this.http.post<TelegramLinkCode>(`${CREDIT_SERVICE_URL}/telegram/link-code`, {});
  }

  telegramStatus(): Observable<TelegramLinkStatus> {
    return this.http.get<TelegramLinkStatus>(`${CREDIT_SERVICE_URL}/telegram/link`);
  }

  unlinkTelegram(): Observable<void> {
    return this.http.delete<void>(`${CREDIT_SERVICE_URL}/telegram/link`);
  }

  // ---- Conseiller
  search(filter: CreditFilter = {}): Observable<CreditRequest[]> {
    return this.http.get<CreditRequest[]>(`${CREDIT_SERVICE_URL}/credits`, { params: params({ ...filter }) });
  }

  stats(from?: string, to?: string): Observable<CreditStats> {
    return this.http.get<CreditStats>(`${CREDIT_SERVICE_URL}/credits/stats`, { params: params({ from, to }) });
  }

  decide(reference: string, decision: 'ACCEPTED' | 'REJECTED', reason: string): Observable<CreditRequest> {
    return this.http.post<CreditRequest>(`${CREDIT_SERVICE_URL}/credits/${reference}/decision`, { decision, reason });
  }

  events(reference: string): Observable<CreditEventInfo[]> {
    return this.http.get<CreditEventInfo[]>(`${CREDIT_SERVICE_URL}/credits/${reference}/events`);
  }

  /** Démonstration : republie le même événement Kafka (même eventId) — aucun doublon ne doit apparaître. */
  replay(eventId: string): Observable<CreditEventInfo> {
    return this.http.post<CreditEventInfo>(`${CREDIT_SERVICE_URL}/credits/events/${eventId}/replay`, {});
  }
}

function params(values: Record<string, string | undefined | null>): HttpParams {
  let p = new HttpParams();
  for (const [k, v] of Object.entries(values)) if (v) p = p.set(k, v);
  return p;
}
