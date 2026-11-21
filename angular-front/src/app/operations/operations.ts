import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { catchError, forkJoin, of } from 'rxjs';
import { Account, Customer, Operation, RequestStatus } from '../model/account.model';
import { OperationService } from '../services/operation.service';
import { AccountService } from '../services/account.service';
import { CustomerService } from '../services/customer.service';
import { AccountInfo, OperationList } from '../shared/operation-list';
import { accountLabel, errorMessage, maskId } from '../shared/account-type';

type Filter = 'ALL' | 'CREDIT' | 'DEBIT' | 'TRANSFER';

@Component({
  selector: 'app-operations',
  imports: [DecimalPipe, OperationList],
  templateUrl: './operations.html',
  styleUrl: './operations.css',
})
export class Operations implements OnInit {
  private operationService = inject(OperationService);
  private accountService = inject(AccountService);
  private customerService = inject(CustomerService);

  protected readonly RequestStatus = RequestStatus;

  status = signal(RequestStatus.LOADING);
  errorMessage = signal('');
  operations = signal<Operation[]>([]);
  accountInfo = signal<Map<string, AccountInfo>>(new Map());

  filter = signal<Filter>('ALL');
  search = signal('');

  totals = computed(() => {
    const ops = this.operations();
    const today = new Date().toDateString();
    return {
      credits: ops.filter((o) => o.type === 'CREDIT').reduce((s, o) => s + o.amount, 0),
      debits: ops.filter((o) => o.type === 'DEBIT').reduce((s, o) => s + o.amount, 0),
      count: ops.length,
      today: ops.filter((o) => new Date(o.date).toDateString() === today).length,
      transfers: ops.filter((o) => o.relatedAccountId && o.type === 'DEBIT').length,
    };
  });

  filtered = computed(() => {
    const f = this.filter();
    const q = this.search().trim().toLowerCase();
    return this.operations().filter((o) => {
      if (f === 'CREDIT' && o.type !== 'CREDIT') return false;
      if (f === 'DEBIT' && o.type !== 'DEBIT') return false;
      if (f === 'TRANSFER' && !o.relatedAccountId) return false;
      if (!q) return true;
      const info = this.accountInfo().get(o.accountId);
      return [o.description, o.accountId, info?.owner, info?.label].some((v) => v?.toLowerCase().includes(q));
    });
  });

  ngOnInit() {
    this.load();
  }

  load() {
    this.status.set(RequestStatus.LOADING);
    forkJoin({
      operations: this.operationService.getAllOperations(),
      accounts: this.accountService.getAccounts().pipe(catchError(() => of([] as Account[]))),
      customers: this.customerService.getCustomers().pipe(catchError(() => of([] as Customer[]))),
    }).subscribe({
      next: ({ operations, accounts, customers }) => {
        const names = new Map(customers.map((c) => [c.id, c.name]));
        this.accountInfo.set(
          new Map(
            accounts.map((a) => [
              a.id!,
              { label: `${accountLabel(a.type)} ${maskId(a.id)}`, owner: names.get(a.customerId) },
            ]),
          ),
        );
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
