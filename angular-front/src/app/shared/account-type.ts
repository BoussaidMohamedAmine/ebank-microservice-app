import { Account } from '../model/account.model';

/** Le backend renvoie "SAVING-ACCOUNT" ou "CURRENT-ACCOUNT". */
export type AccountKind = 'SAVING' | 'CURRENT' | 'OTHER';

export function accountKind(type?: string): AccountKind {
  const t = (type || '').toUpperCase();
  if (t.startsWith('SAVING')) return 'SAVING';
  if (t.startsWith('CURRENT')) return 'CURRENT';
  return 'OTHER';
}

export function accountLabel(type?: string): string {
  switch (accountKind(type)) {
    case 'SAVING':
      return 'Épargne';
    case 'CURRENT':
      return 'Courant';
    default:
      return type || '—';
  }
}

export function accountPill(type?: string): string {
  switch (accountKind(type)) {
    case 'SAVING':
      return 'pill pill-violet';
    case 'CURRENT':
      return 'pill pill-green';
    default:
      return 'pill pill-orange';
  }
}

export function errorMessage(error: any): string {
  if (error?.status === 0) return 'Impossible de joindre le serveur. Les services sont-ils démarrés ?';
  // Les services renvoient {status, message}
  if (error?.error?.message) return error.error.message;
  switch (error?.status) {
    case 401:
      return 'Session expirée : reconnectez-vous.';
    case 403:
      return "Accès refusé : vous n'avez pas les droits pour cette action.";
    case 404:
      return 'Ressource introuvable (le service démarre peut-être encore, réessayez dans quelques secondes).';
    case 503:
      return 'Service momentanément indisponible, réessayez dans quelques secondes.';
  }
  return error?.message || error?.statusText || 'Erreur inconnue';
}

/** Pourquoi ce compte ne peut pas être supprimé ('' si rien ne s'y oppose) ; le serveur revérifie. */
export function deleteBlocked(account: Account): string {
  if (!account.balance) return '';
  const balance = account.balance.toLocaleString('fr-FR', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  return `Il reste ${balance} MAD sur ce compte. Le client titulaire doit d'abord le vider (débit ou virement).`;
}

/** "•••• 1A2B" : fin d'un identifiant de compte, lisible. */
export function maskId(id?: string | null): string {
  return id ? `•••• ${id.slice(-4).toUpperCase()}` : '—';
}
