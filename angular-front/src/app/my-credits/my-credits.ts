import { Component, inject, OnInit, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { CreditRequest, TelegramLinkCode, TelegramLinkStatus } from '../model/account.model';
import { CreditService } from '../services/credit.service';
import { errorMessage } from '../shared/account-type';
import { channelIcon, channelLabel, creditStatusLabel, creditStatusPill } from '../shared/credit-format';

type Step = 'form' | 'confirm' | 'done';

/**
 * Espace client « Mes crédits » :
 * - dépôt depuis Angular en 3 temps (saisie → récapitulatif à confirmer → référence) ;
 * - liaison du compte Telegram (code à usage unique) pour déposer aussi depuis le chatbot ;
 * - toutes les demandes du client, quel que soit le canal, avec leur statut.
 */
@Component({
  selector: 'app-my-credits',
  imports: [DatePipe, DecimalPipe, FormsModule],
  templateUrl: './my-credits.html',
  styleUrl: './my-credits.css',
})
export class MyCredits implements OnInit {
  private credits = inject(CreditService);

  protected readonly statusLabel = creditStatusLabel;
  protected readonly statusPill = creditStatusPill;
  protected readonly channelLabel = channelLabel;
  protected readonly channelIcon = channelIcon;
  protected readonly durations = [12, 24, 36, 60, 120, 240];

  // ---- Dépôt
  step = signal<Step>('form');
  amount: number | null = null;
  durationMonths: number | null = null;
  submitting = signal(false);
  formError = signal('');
  created = signal<CreditRequest | null>(null);

  // ---- Liste
  list = signal<CreditRequest[]>([]);
  loading = signal(true);
  listError = signal('');

  // ---- Telegram
  link = signal<TelegramLinkStatus | null>(null);
  code = signal<TelegramLinkCode | null>(null);
  linkError = signal('');
  generating = signal(false);

  ngOnInit() {
    this.load();
    this.loadLink();
  }

  load() {
    this.loading.set(true);
    this.credits.mine().subscribe({
      next: (l) => {
        this.list.set(l);
        this.loading.set(false);
        this.listError.set('');
      },
      error: (e) => {
        this.listError.set(errorMessage(e));
        this.loading.set(false);
      },
    });
  }

  /** Étape 1 → 2 : contrôle local puis récapitulatif (rien n'est encore envoyé). */
  review() {
    this.formError.set('');
    const a = Number(this.amount);
    const d = Number(this.durationMonths);
    if (!a || a < 1000 || a > 2_000_000) return this.formError.set('Le montant doit être compris entre 1 000 et 2 000 000 MAD.');
    if (!d || d < 6 || d > 360 || !Number.isInteger(d)) return this.formError.set('La durée doit être un nombre de mois entre 6 et 360.');
    this.step.set('confirm');
  }

  /** Étape 2 → 3 : confirmation explicite, la demande est déposée. */
  confirm() {
    this.submitting.set(true);
    this.formError.set('');
    this.credits.submit(Number(this.amount), Number(this.durationMonths)).subscribe({
      next: (c) => {
        this.submitting.set(false);
        this.created.set(c);
        this.step.set('done');
        this.load();
      },
      error: (e) => {
        this.submitting.set(false);
        this.formError.set(errorMessage(e));
        this.step.set('form');
      },
    });
  }

  restart() {
    this.amount = null;
    this.durationMonths = null;
    this.created.set(null);
    this.formError.set('');
    this.step.set('form');
  }

  // ---- Telegram
  loadLink() {
    this.credits.telegramStatus().subscribe({ next: (s) => this.link.set(s), error: () => this.link.set(null) });
  }

  generateCode() {
    this.generating.set(true);
    this.linkError.set('');
    this.credits.newTelegramCode().subscribe({
      next: (c) => {
        this.code.set(c);
        this.generating.set(false);
      },
      error: (e) => {
        this.linkError.set(errorMessage(e));
        this.generating.set(false);
      },
    });
  }

  unlink() {
    this.credits.unlinkTelegram().subscribe({
      next: () => {
        this.code.set(null);
        this.loadLink();
      },
      error: (e) => this.linkError.set(errorMessage(e)),
    });
  }

  copy(text: string) {
    navigator.clipboard?.writeText(text);
  }
}
