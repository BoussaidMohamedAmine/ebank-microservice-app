import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Customer } from '../model/account.model';
import { CUSTOMER_SERVICE_URL } from './api.config';

@Injectable({ providedIn: 'root' })
export class CustomerService {
  private http = inject(HttpClient);

  getCustomers(): Observable<Customer[]> {
    return this.http.get<Customer[]>(`${CUSTOMER_SERVICE_URL}/customers`);
  }

  getCustomerById(id: number): Observable<Customer> {
    return this.http.get<Customer>(`${CUSTOMER_SERVICE_URL}/customers/${id}`);
  }

  saveCustomer(customer: Customer): Observable<Customer> {
    return this.http.post<Customer>(`${CUSTOMER_SERVICE_URL}/customers`, customer);
  }

  /** Crée l'utilisateur Keycloak (rôle CLIENT, attribut customerId) rattaché à la fiche client. */
  createAccess(customerId: number, username: string, password: string): Observable<{ username: string; keycloakId: string }> {
    return this.http.post<{ username: string; keycloakId: string }>(`${CUSTOMER_SERVICE_URL}/customers/${customerId}/access`, { username, password });
  }

  /** ADMIN : fiche + accès Keycloak — erreur 409 s'il reste un compte ou une demande de crédit en attente */
  deleteCustomer(id: number): Observable<void> {
    return this.http.delete<void>(`${CUSTOMER_SERVICE_URL}/customers/${id}`);
  }
}
