import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { Account, Operation, RequestStatus } from '../model/account.model';
import { AccountService } from '../services/account.service';
import { OperationService } from '../services/operation.service';
import { AuthService } from '../services/auth.service';
import { AccountInfo, OperationList } from '../shared/operation-list';
import { accountKind, accountLabel, errorMessage, maskId } from '../shared/account-type';

/** Espace d'un client : uniquement SES comptes et SES opérations (/me/... côté back-end). */
@Component({
  selector: 'app-my-space',
  imports: [DatePipe, DecimalPipe, RouterLink, OperationList],
  templateUrl: './my-space.html',
  styleUrl: './my-space.css',
})
export class MySpace implements OnInit {
  private accountService = inject(AccountService);
  private operationService = inject(OperationService);
  protected readonly auth = inject(AuthService);

  protected readonly RequestStatus = RequestStatus;
  protected readonly label = accountLabel;
  protected readonly kind = accountKind;
  protected readonly mask = maskId;

  status = signal(RequestStatus.LOADING);
  errorMessage = signal('');
  accounts = signal<Account[]>([]);
  operations = signal<Operation[]>([]);

  total = computed(() => this.accounts().reduce((s, a) => s + (a.balance ?? 0), 0));

  /** Entrées / sorties des 30 derniers jours */
  month = computed(() => {
    const since = Date.now() - 30 * 24 * 3600 * 1000;
    const recent = this.operations().filter((o) => new Date(o.date).getTime() >= since);
    return {
      in: recent.filter((o) => o.type === 'CREDIT').reduce((s, o) => s + o.amount, 0),
      out: recent.filter((o) => o.type === 'DEBIT').reduce((s, o) => s + o.amount, 0),
    };
  });

  accountInfo = computed(
    () => new Map<string, AccountInfo>(this.accounts().map((a) => [a.id!, { label: `${accountLabel(a.type)} ${maskId(a.id)}` }])),
  );

  readonly today = new Date();

  greeting = (() => {
    const h = new Date().getHours();
    return h < 18 ? 'Bonjour' : 'Bonsoir';
  })();

  ngOnInit() {
    this.load();
  }

  load() {
    this.status.set(RequestStatus.LOADING);
    forkJoin({
      accounts: this.accountService.getMyAccounts(),
      operations: this.operationService.getMyOperations(),
    }).subscribe({
      next: ({ accounts, operations }) => {
        this.accounts.set(accounts);
        this.operations.set(operations);
        this.status.set(RequestStatus.SUCCESS);
      },
      error: (err) => {
        this.errorMessage.set(errorMessage(err));
        this.status.set(RequestStatus.ERROR);
      },
    });
  }
}
