export interface Customer {
  id?: number;
  name?: string;
  email?: string;
}

export interface Account {
  id?: string;
  balance?: number;
  createdAt?: string;
  type?: string;
  customerId?: number;
  customer?: Customer;
}

export enum RequestStatus {
  LOADING = 0,
  SUCCESS = 1,
  ERROR = 2,
}

export interface DataState<T> {
  data?: T;
  status: RequestStatus;
  errorMessage?: string;
}

export interface AccountListState {
  accounts?: Account[];
  status?: RequestStatus;
  errorMessage?: string;
}

export interface ChatMessage {
  from: 'user' | 'bot';
  content: string;
}

// ---------------------------------------------------------------------------
// Opérations (crédit / débit / virement)
// ---------------------------------------------------------------------------
export type OperationType = 'CREDIT' | 'DEBIT';

export interface Operation {
  id: number;
  date: string;
  amount: number;
  type: OperationType;
  description?: string;
  accountId: string;
  balanceAfter?: number;
  /** Pour un virement : l'autre compte */
  relatedAccountId?: string;
}

// ---------------------------------------------------------------------------
// Authentification
// ---------------------------------------------------------------------------
export type Role = 'ADMIN' | 'CLIENT';

export interface AuthUser {
  id: number;
  username: string;
  role: Role;
  customerId?: number | null;
  fullName?: string;
}

export interface LoginResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  user: AuthUser;
}
