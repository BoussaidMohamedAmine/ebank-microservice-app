import { Component, computed, input } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { Operation } from '../model/account.model';
import { maskId } from './account-type';

/** Informations facultatives pour afficher un compte (libellé, titulaire). */
export interface AccountInfo {
  label: string;
  owner?: string;
}

interface DayGroup {
  key: string;
  date: Date;
  items: Operation[];
}

/**
 * Historique d'opérations groupé par jour : icône, libellé, compte, montant signé, solde après.
 * Réutilisé par le détail d'un compte, la page Opérations, l'espace client et le tableau de bord.
 */
@Component({
  selector: 'app-operation-list',
  imports: [DatePipe, DecimalPipe, RouterLink],
  templateUrl: './operation-list.html',
  styleUrl: './operation-list.css',
})
export class OperationList {
  operations = input<Operation[]>([]);
  /** Affiche le compte concerné (pages multi-comptes) */
  showAccount = input(false);
  /** Libellés des comptes : id -> {label, owner} */
  accounts = input<Map<string, AccountInfo>>(new Map());
  /** Affiche le solde après chaque opération */
  showBalance = input(true);
  /** Nombre maximum de lignes (0 = toutes) */
  limit = input(0);
  emptyText = input('Aucune opération pour le moment.');

  protected readonly mask = maskId;

  groups = computed<DayGroup[]>(() => {
    const list = this.limit() > 0 ? this.operations().slice(0, this.limit()) : this.operations();
    const map = new Map<string, DayGroup>();
    for (const op of list) {
      const d = new Date(op.date);
      const key = d.toDateString();
      if (!map.has(key)) map.set(key, { key, date: d, items: [] });
      map.get(key)!.items.push(op);
    }
    return [...map.values()];
  });

  dayLabel(date: Date): string | null {
    const today = new Date();
    const yesterday = new Date();
    yesterday.setDate(today.getDate() - 1);
    if (date.toDateString() === today.toDateString()) return "Aujourd'hui";
    if (date.toDateString() === yesterday.toDateString()) return 'Hier';
    return null; // affiché avec le pipe date
  }

  accountLabel(id: string): string {
    return this.accounts().get(id)?.label ?? maskId(id);
  }

  owner(id: string): string | undefined {
    return this.accounts().get(id)?.owner;
  }
}
