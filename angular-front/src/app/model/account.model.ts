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
export type Role = 'CONSEILLER' | 'CLIENT';

export interface AuthUser {
  id: number;
  username: string;
  role: Role;
  /** Conseiller qui a aussi le rôle ADMIN : peut supprimer des comptes et des clients */
  admin?: boolean;
  customerId?: number | null;
  fullName?: string;
}

export interface LoginResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  user: AuthUser;
}

// ---------------------------------------------------------------------------
// Demandes de crédit (credit-service)
// ---------------------------------------------------------------------------
export type CreditStatus = 'PENDING' | 'ACCEPTED' | 'REJECTED';
export type CreditChannel = 'WEB' | 'TELEGRAM';

export interface CreditRequest {
  reference: string;
  customerId: number;
  customerName?: string;
  amount: number;
  durationMonths: number;
  channel: CreditChannel;
  status: CreditStatus;
  decisionReason?: string;
  decidedBy?: string;
  createdAt: string;
  decidedAt?: string;
}

export interface CreditStats {
  pending: number;
  accepted: number;
  rejected: number;
  total: number;
  web: number;
  telegram: number;
  /** délai moyen dépôt → décision, en secondes (null si aucune demande traitée) */
  averageDecisionSeconds: number | null;
}

export interface CreditEventInfo {
  eventId: string;
  eventType: 'CREDIT_REQUESTED' | 'CREDIT_DECIDED';
  topic: string;
  reference: string;
  createdAt: string;
  publishedAt?: string;
  replayCount: number;
  lastReplayedAt?: string;
}

export interface TelegramLinkCode {
  code: string;
  expiresAt: string;
  botUsername?: string;
  deepLink?: string;
}

export interface TelegramLinkStatus {
  linked: boolean;
  telegramUsername?: string;
  linkedAt?: string;
}

// ---------------------------------------------------------------------------
// Notifications (notification-service)
// ---------------------------------------------------------------------------
export interface AppNotification {
  id: number;
  eventId: string;
  reference: string;
  status: CreditStatus;
  title: string;
  message: string;
  read: boolean;
  createdAt: string;
}

// ---------------------------------------------------------------------------
// Journal d'audit et tableau de bord Kafka (reporting-service)
// ---------------------------------------------------------------------------
export interface AuditEntry {
  id: number;
  eventId: string;
  eventType: 'CREDIT_REQUESTED' | 'CREDIT_DECIDED';
  reference: string;
  customerName?: string;
  channel?: CreditChannel;
  status: CreditStatus;
  amount: number;
  durationMonths: number;
  decisionReason?: string;
  decidedBy?: string;
  occurredAt: string;
  receivedAt: string;
  kafkaPartition: number;
  kafkaOffset: number;
}

export interface KafkaDashboardStats extends CreditStats {
  processedEvents: number;
  lastEventAt?: string;
}
