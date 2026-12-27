import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Account } from '../model/account.model';
import { EBANK_SERVICE_URL } from './api.config';

@Injectable({ providedIn: 'root' })
export class AccountService {
  private http = inject(HttpClient);

  getAccounts(): Observable<Account[]> {
    return this.http.get<Account[]>(`${EBANK_SERVICE_URL}/accounts`);
  }

  getAccountById(id: string): Observable<Account> {
    return this.http.get<Account>(`${EBANK_SERVICE_URL}/accounts/${id}`);
  }

  getAccountsByCustomer(customerId: number): Observable<Account[]> {
    return this.http.get<Account[]>(`${EBANK_SERVICE_URL}/accounts/customer/${customerId}`);
  }

  /** CLIENT : ses propres comptes */
  getMyAccounts(): Observable<Account[]> {
    return this.http.get<Account[]>(`${EBANK_SERVICE_URL}/me/accounts`);
  }

  saveAccount(account: Account): Observable<Account> {
    return this.http.post<Account>(`${EBANK_SERVICE_URL}/accounts`, account);
  }

  /** ADMIN — erreur 409 si le solde n'est pas nul */
  deleteAccount(id: string): Observable<void> {
    return this.http.delete<void>(`${EBANK_SERVICE_URL}/accounts/${id}`);
  }
}
