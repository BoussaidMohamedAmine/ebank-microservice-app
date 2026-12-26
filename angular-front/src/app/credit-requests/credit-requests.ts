import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { catchError, forkJoin, of } from 'rxjs';
import {
  AuditEntry,
  CreditChannel,
  CreditEventInfo,
  CreditRequest,
  CreditStats,
  CreditStatus,
  KafkaDashboardStats,
} from '../model/account.model';
import { CreditService } from '../services/credit.service';
import { ReportingService } from '../services/reporting.service';
import { errorMessage } from '../shared/account-type';
import { channelIcon, channelLabel, creditStatusLabel, creditStatusPill, formatDelay, isoDaysAgo } from '../shared/credit-format';

/**
 * Tableau de bord du conseiller :
 * - indicateurs (en attente, acceptées, refusées, délai moyen) sur une période de dépôt, les deux canaux confondus ;
 * - extension « tableau de bord Kafka » : les mêmes indicateurs recalculés à partir des événements (reporting-service) ;
 * - liste des demandes, décision avec motif ;
 * - extension « journal d'audit » et démonstration du rejeu d'un événement (idempotence).
 */
@Component({
  selector: 'app-credit-requests',
  imports: [DatePipe, DecimalPipe, FormsModule],
  templateUrl: './credit-requests.html',
  styleUrl: './credit-requests.css',
})
export class CreditRequests implements OnInit {
  private credits = inject(CreditService);
  private reporting = inject(ReportingService);

  protected readonly statusLabel = creditStatusLabel;
  protected readonly statusPill = creditStatusPill;
  protected readonly channelLabel = channelLabel;
  protected readonly channelIcon = channelIcon;
  protected readonly delay = formatDelay;

  // ---- Filtres
  from = '';
  to = '';
  period = signal<'all' | '7' | '30' | 'custom'>('all');
  status = signal<CreditStatus | ''>('');
  channel = signal<CreditChannel | ''>('');

  // ---- Données
  stats = signal<CreditStats | null>(null);
  kafka = signal<KafkaDashboardStats | null>(null);
  kafkaError = signal('');
  list = signal<CreditRequest[]>([]);
  loading = signal(true);
  error = signal('');

  /** La vue Kafka (reporting-service) donne-t-elle les mêmes compteurs que la base du service de crédit ? */
  consistent = computed(() => {
    const a = this.stats();
    const b = this.kafka();
    return !!a && !!b && a.pending === b.pending && a.accepted === b.accepted && a.rejected === b.rejected;
  });

  filtered = computed(() =>
    this.list().filter((c) => (!this.status() || c.status === this.status()) && (!this.channel() || c.channel === this.channel())),
  );

  // ---- Panneau de détail
  selected = signal<CreditRequest | null>(null);
  reason = '';
  deciding = signal(false);
  decisionError = signal('');
  audit = signal<AuditEntry[]>([]);
  events = signal<CreditEventInfo[]>([]);
  replayMessage = signal('');

  decisionSeconds(c: CreditRequest): number | null {
    return c.decidedAt ? (new Date(c.decidedAt).getTime() - new Date(c.createdAt).getTime()) / 1000 : null;
  }

  ngOnInit() {
    this.load();
  }

  setPeriod(p: 'all' | '7' | '30') {
    this.period.set(p);
    this.from = p === 'all' ? '' : isoDaysAgo(Number(p));
    this.to = '';
    this.load();
  }

  customPeriod() {
    this.period.set('custom');
    this.load();
  }

  load() {
    this.loading.set(true);
    this.error.set('');
    const from = this.from || undefined;
    const to = this.to || undefined;
    forkJoin({
      stats: this.credits.stats(from, to),
      list: this.credits.search({ from, to }),
    }).subscribe({
      next: ({ stats, list }) => {
        this.stats.set(stats);
        this.list.set(list);
        this.loading.set(false);
        const sel = this.selected();
        if (sel) this.selected.set(list.find((c) => c.reference === sel.reference) ?? sel);
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.loading.set(false);
      },
    });
    this.reporting.kafkaStats(from, to).subscribe({
      next: (k) => {
        this.kafka.set(k);
        this.kafkaError.set('');
      },
      error: (e) => this.kafkaError.set(errorMessage(e)),
    });
  }

  open(c: CreditRequest) {
    this.selected.set(c);
    this.reason = '';
    this.decisionError.set('');
    this.replayMessage.set('');
    this.loadTrail(c.reference);
  }

  close() {
    this.selected.set(null);
  }

  decide(decision: 'ACCEPTED' | 'REJECTED') {
    const c = this.selected();
    if (!c) return;
    if (this.reason.trim().length < 3) return this.decisionError.set('Le motif est obligatoire (3 caractères minimum).');
    this.deciding.set(true);
    this.decisionError.set('');
    this.credits.decide(c.reference, decision, this.reason.trim()).subscribe({
      next: (updated) => {
        this.deciding.set(false);
        this.selected.set(updated);
        this.load();
        // Le journal et la vue Kafka sont alimentés de façon asynchrone : on les relit un peu après
        setTimeout(() => this.loadTrail(updated.reference), 2500);
        setTimeout(() => this.load(), 2500);
      },
      error: (e) => {
        this.deciding.set(false);
        this.decisionError.set(errorMessage(e));
      },
    });
  }

  replay(e: CreditEventInfo) {
    this.credits.replay(e.eventId).subscribe({
      next: (r) => {
        this.replayMessage.set(`Événement ${r.eventType} republié (rejeu n°${r.replayCount}). Les compteurs, le journal et les notifications ne doivent pas changer.`);
        setTimeout(() => {
          this.loadTrail(e.reference);
          this.load();
        }, 2500);
      },
      error: (err) => this.replayMessage.set(errorMessage(err)),
    });
  }

  private loadTrail(reference: string) {
    forkJoin({
      audit: this.reporting.history(reference).pipe(catchError(() => of([] as AuditEntry[]))),
      events: this.credits.events(reference).pipe(catchError(() => of([] as CreditEventInfo[]))),
    }).subscribe(({ audit, events }) => {
      this.audit.set(audit);
      this.events.set(events);
    });
  }
}
