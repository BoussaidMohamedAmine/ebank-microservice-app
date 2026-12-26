import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Operation } from '../model/account.model';
import { EBANK_SERVICE_URL } from './api.config';

@Injectable({ providedIn: 'root' })
export class OperationService {
  private http = inject(HttpClient);

  /** CLIENT (propriétaire du compte) */
  credit(accountId: string, amount: number, description?: string): Observable<Operation> {
    return this.http.post<Operation>(`${EBANK_SERVICE_URL}/accounts/${accountId}/credit`, { amount, description });
  }

  /** CLIENT (propriétaire du compte) — erreur 400 "Solde insuffisant" si le solde ne suffit pas */
  debit(accountId: string, amount: number, description?: string): Observable<Operation> {
    return this.http.post<Operation>(`${EBANK_SERVICE_URL}/accounts/${accountId}/debit`, { amount, description });
  }

  /** CLIENT (propriétaire du compte) — renvoie le débit et le crédit créés */
  transfer(fromAccountId: string, toAccountId: string, amount: number, description?: string): Observable<Operation[]> {
    return this.http.post<Operation[]>(`${EBANK_SERVICE_URL}/accounts/transfer`, {
      fromAccountId,
      toAccountId,
      amount,
      description,
    });
  }

  /** CONSEILLER ou propriétaire du compte */
  getAccountOperations(accountId: string): Observable<Operation[]> {
    return this.http.get<Operation[]>(`${EBANK_SERVICE_URL}/accounts/${accountId}/operations`);
  }

  /** CONSEILLER */
  getAllOperations(): Observable<Operation[]> {
    return this.http.get<Operation[]>(`${EBANK_SERVICE_URL}/operations`);
  }

  /** CLIENT */
  getMyOperations(): Observable<Operation[]> {
    return this.http.get<Operation[]>(`${EBANK_SERVICE_URL}/me/operations`);
  }
}
