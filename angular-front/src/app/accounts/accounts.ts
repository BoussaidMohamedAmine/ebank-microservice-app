import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { catchError, forkJoin, of } from 'rxjs';
import { Account, Customer, Operation, RequestStatus } from '../model/account.model';
import { AccountService } from '../services/account.service';
import { CustomerService } from '../services/customer.service';
import { OperationService } from '../services/operation.service';
import { AuthService } from '../services/auth.service';
import { Avatar } from '../shared/avatar';
import { ConfirmDelete } from '../shared/confirm-delete';
import { AccountInfo, OperationList } from '../shared/operation-list';
import { AccountKind, accountKind, accountLabel, accountPill, deleteBlocked, errorMessage, maskId } from '../shared/account-type';

type Filter = 'ALL' | AccountKind;

@Component({
  imports: [DatePipe, DecimalPipe, RouterLink, Avatar, ConfirmDelete, OperationList],
  selector: 'app-accounts',
  styleUrl: './accounts.css',
  templateUrl: './accounts.html',
})
export class Accounts implements OnInit {
  private accountService = inject(AccountService);
  private customerService = inject(CustomerService);
  private router = inject(Router);
  private operationService = inject(OperationService);

  protected readonly auth = inject(AuthService);

  protected readonly RequestStatus = RequestStatus;
  protected readonly label = accountLabel;
  protected readonly pill = accountPill;
  protected readonly mask = maskId;
  protected readonly deleteBlocked = deleteBlocked;

  status = signal<RequestStatus>(RequestStatus.LOADING);
  errorMessage = signal('');
  accounts = signal<Account[]>([]);
  customers = signal<Map<number, Customer>>(new Map());
  recentOperations = signal<Operation[]>([]);

  /** Libellé et titulaire de chaque compte, pour la carte « Dernières opérations » */
  accountInfo = computed(
    () =>
      new Map<string, AccountInfo>(
        this.accounts().map((a) => [a.id!, { label: `${accountLabel(a.type)} ${maskId(a.id)}`, owner: this.customerOf(a)?.name }]),
      ),
  );

  filter = signal<Filter>('ALL');
  search = signal('');

  counts = computed(() => {
    const list = this.accounts();
    return {
      ALL: list.length,
      SAVING: list.filter((a) => accountKind(a.type) === 'SAVING').length,
      CURRENT: list.filter((a) => accountKind(a.type) === 'CURRENT').length,
    };
  });

  totalBalance = computed(() => this.accounts().reduce((sum, a) => sum + (a.balance ?? 0), 0));
  averageBalance = computed(() => (this.accounts().length ? this.totalBalance() / this.accounts().length : 0));

  filtered = computed(() => {
    const f = this.filter();
    const q = this.search().trim().toLowerCase();
    return this.accounts().filter((a) => {
      if (f !== 'ALL' && accountKind(a.type) !== f) return false;
      if (!q) return true;
      const c = this.customerOf(a);
      return [a.id, c?.name, c?.email, a.type].some((v) => v?.toLowerCase().includes(q));
    });
  });

  ngOnInit() {
    this.load();
  }

  load() {
    this.status.set(RequestStatus.LOADING);
    forkJoin({
      accounts: this.accountService.getAccounts(),
      // Si customer-service ne répond pas, on affiche quand même les comptes
      customers: this.customerService.getCustomers().pipe(catchError(() => of([] as Customer[]))),
      operations: this.operationService.getAllOperations().pipe(catchError(() => of([] as Operation[]))),
    }).subscribe({
      next: ({ accounts, customers, operations }) => {
        this.recentOperations.set(operations.slice(0, 6));
        this.accounts.set(accounts);
        this.customers.set(new Map(customers.map((c) => [c.id!, c])));
        this.status.set(RequestStatus.SUCCESS);
      },
      error: (err) => {
        this.errorMessage.set(errorMessage(err));
        this.status.set(RequestStatus.ERROR);
      },
    });
  }

  customerOf(account: Account): Customer | undefined {
    return account.customerId != null ? this.customers().get(account.customerId) : undefined;
  }

  open(account: Account) {
    this.router.navigate(['/accounts', account.id]);
  }

  // ---------- Suppression (administrateur) ----------
  toDelete = signal<Account | null>(null);
  deleting = signal(false);
  deleteError = signal('');
  notice = signal('');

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
        this.notice.set(`Compte ${maskId(account.id)} supprimé.`);
        this.load();
      },
      error: (err) => {
        this.deleting.set(false);
        this.deleteError.set(errorMessage(err));
      },
    });
  }
}
