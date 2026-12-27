import { Component, computed, DestroyRef, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { catchError, Observable, of } from 'rxjs';
import { Account, DataState, Operation, RequestStatus } from '../model/account.model';
import { AccountService } from '../services/account.service';
import { OperationService } from '../services/operation.service';
import { AuthService } from '../services/auth.service';
import { Avatar } from '../shared/avatar';
import { ConfirmDelete } from '../shared/confirm-delete';
import { OperationList } from '../shared/operation-list';
import { accountKind, accountLabel, accountPill, deleteBlocked, errorMessage, maskId } from '../shared/account-type';

type Mode = 'CREDIT' | 'DEBIT' | 'TRANSFER';

const money = new Intl.NumberFormat('fr-FR', { minimumFractionDigits: 2, maximumFractionDigits: 2 });

@Component({
  imports: [DatePipe, DecimalPipe, FormsModule, RouterLink, Avatar, ConfirmDelete, OperationList],
  selector: 'app-account-details',
  templateUrl: './account-details.html',
  styleUrl: './account-details.css',
})
export class AccountDetails {
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private accountService = inject(AccountService);
  private operationService = inject(OperationService);
  protected readonly auth = inject(AuthService);

  protected readonly RequestStatus = RequestStatus;
  protected readonly label = accountLabel;
  protected readonly pill = accountPill;
  protected readonly kind = accountKind;
  protected readonly mask = maskId;
  protected readonly deleteBlocked = deleteBlocked;

  private accountId = '';
  state = signal<DataState<Account>>({ status: RequestStatus.LOADING });
  siblings = signal<Account[]>([]);
  operations = signal<Operation[]>([]);
  copied = signal(false);

  // ---------- Formulaire d'opération (client titulaire uniquement) ----------
  mode = signal<Mode>('CREDIT');
  amount: number | null = null;
  description = '';
  /** Destination d'un virement : id d'un de ses comptes, ou 'OTHER' pour saisir l'id d'un autre compte */
  targetId = '';
  externalId = '';
  submitting = signal(false);
  formError = signal('');
  formSuccess = signal('');

  /** Seul le client propriétaire du compte peut faire une opération ; l'administrateur consulte. */
  isOwner = computed(() => {
    const user = this.auth.user();
    const acc = this.state().data;
    return !!user && user.role === 'CLIENT' && acc?.customerId != null && user.customerId === acc.customerId;
  });

  /** Destinations proposées : les autres comptes du client ("Épargne •••• 1A2B — 12 000,00 MAD") */
  targets = computed(() =>
    this.siblings().map((a) => ({
      id: a.id!,
      label: `${accountLabel(a.type)} ${maskId(a.id)} — ${money.format(a.balance ?? 0)} MAD`,
    })),
  );

  maskedId = computed(() => {
    const id = this.state().data?.id ?? '';
    return id ? `•••• •••• ${id.slice(-4).toUpperCase()}` : '';
  });

  constructor() {
    this.route.paramMap.pipe(takeUntilDestroyed(inject(DestroyRef))).subscribe((params) => {
      this.accountId = params.get('id')!;
      this.resetForm();
      this.load(true);
    });
  }

  /** Charge le compte, ses opérations et les autres comptes du client. */
  load(showSkeleton = false) {
    if (showSkeleton) this.state.set({ status: RequestStatus.LOADING });
    this.accountService.getAccountById(this.accountId).subscribe({
      next: (data) => {
        this.state.set({ data, status: RequestStatus.SUCCESS });
        if (data.customerId != null) {
          this.accountService
            .getAccountsByCustomer(data.customerId)
            .pipe(catchError(() => of([] as Account[])))
            .subscribe((list) => this.siblings.set(list.filter((a) => a.id !== data.id)));
        }
      },
      error: (err) => this.state.set({ status: RequestStatus.ERROR, errorMessage: errorMessage(err) }),
    });
    this.operationService
      .getAccountOperations(this.accountId)
      .pipe(catchError(() => of([] as Operation[])))
      .subscribe((ops) => this.operations.set(ops));
  }

  setMode(mode: Mode) {
    this.mode.set(mode);
    this.formError.set('');
    this.formSuccess.set('');
  }

  /** Compte destinataire du virement (un de ses comptes, ou l'identifiant saisi). */
  private destination(): string {
    return this.targetId === 'OTHER' ? this.externalId.trim() : this.targetId;
  }

  submit() {
    const amount = Number(this.amount);
    const balance = this.state().data?.balance ?? 0;
    this.formError.set('');
    this.formSuccess.set('');

    if (!amount || amount <= 0) return this.formError.set('Saisissez un montant positif.');
    if (this.mode() !== 'CREDIT' && amount > balance) {
      return this.formError.set(`Solde insuffisant : ${money.format(balance)} MAD disponibles.`);
    }
    if (this.mode() === 'TRANSFER') {
      if (!this.destination()) return this.formError.set('Choisissez ou saisissez le compte destinataire.');
      if (this.destination() === this.accountId) return this.formError.set('Le compte destinataire doit être différent.');
    }

    const description = this.description.trim() || undefined;
    let request: Observable<unknown>;
    let done: string;
    switch (this.mode()) {
      case 'CREDIT':
        request = this.operationService.credit(this.accountId, amount, description);
        done = `Crédit de ${money.format(amount)} MAD effectué.`;
        break;
      case 'DEBIT':
        request = this.operationService.debit(this.accountId, amount, description);
        done = `Débit de ${money.format(amount)} MAD effectué.`;
        break;
      default: {
        const to = this.destination();
        request = this.operationService.transfer(this.accountId, to, amount, description);
        done = `Virement de ${money.format(amount)} MAD effectué vers ${maskId(to)}.`;
      }
    }

    this.submitting.set(true);
    request.subscribe({
      next: () => {
        this.submitting.set(false);
        this.formSuccess.set(done);
        this.amount = null;
        this.description = '';
        this.externalId = '';
        this.load(); // met à jour le solde et l'historique
      },
      error: (err) => {
        this.submitting.set(false);
        this.formError.set(errorMessage(err));
      },
    });
  }

  copyId() {
    const id = this.state().data?.id;
    if (!id) return;
    navigator.clipboard?.writeText(id).then(() => {
      this.copied.set(true);
      setTimeout(() => this.copied.set(false), 1500);
    });
  }

  // ---------- Suppression (administrateur) ----------
  toDelete = signal<Account | null>(null);
  deleting = signal(false);
  deleteError = signal('');
  
  askDelete(account: Account) {
    this.deleteError.set('');
    this.toDelete.set(account);
  }

  deleteAccount(account: Account) {
    this.deleting.set(true);
    this.deleteError.set('');
    this.accountService.deleteAccount(account.id!).subscribe({
      next: () => {
        this.deleting.set(false);
        this.toDelete.set(null);
        this.router.navigate(['/customers'], { queryParams: { id: account.customerId } });
      },
      error: (err) => {
        this.deleting.set(false);
        this.deleteError.set(errorMessage(err));
      },
    });
  }

  private resetForm() {
    this.mode.set('CREDIT');
    this.amount = null;
    this.description = '';
    this.targetId = '';
    this.externalId = '';
    this.formError.set('');
    this.formSuccess.set('');
  }
}
