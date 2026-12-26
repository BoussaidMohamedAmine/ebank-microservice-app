import { CreditChannel, CreditStatus } from '../model/account.model';

export function creditStatusLabel(s?: CreditStatus | string): string {
  return s === 'PENDING' ? 'En attente' : s === 'ACCEPTED' ? 'Acceptée' : s === 'REJECTED' ? 'Refusée' : (s ?? '—');
}

export function creditStatusPill(s?: CreditStatus | string): string {
  return s === 'ACCEPTED' ? 'pill pill-green' : s === 'REJECTED' ? 'pill pill-red' : 'pill pill-orange';
}

export function channelLabel(c?: CreditChannel | string): string {
  return c === 'TELEGRAM' ? 'Telegram' : c === 'WEB' ? 'Web' : (c ?? '—');
}

export function channelIcon(c?: CreditChannel | string): string {
  return c === 'TELEGRAM' ? 'bi-telegram' : 'bi-globe2';
}

/** Durée lisible : 2 j 3 h, 3 h 15 min, 4 min 10 s… */
export function formatDelay(seconds: number | null | undefined): string {
  if (seconds == null) return '—';
  const s = Math.round(seconds);
  const d = Math.floor(s / 86400);
  const h = Math.floor((s % 86400) / 3600);
  const m = Math.floor((s % 3600) / 60);
  if (d > 0) return `${d} j ${h} h`;
  if (h > 0) return `${h} h ${m} min`;
  if (m > 0) return `${m} min ${s % 60} s`;
  return `${s} s`;
}

/** Date du jour - n jours, au format yyyy-MM-dd (filtres de période). */
export function isoDaysAgo(n: number): string {
  const d = new Date();
  d.setDate(d.getDate() - n);
  return d.toLocaleDateString('sv-SE'); // format ISO local
}
