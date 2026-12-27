import { Component, computed, effect, inject, input, OnInit, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { catchError, forkJoin, of } from 'rxjs';
import { Account, Customer, RequestStatus } from '../model/account.model';
import { CustomerService } from '../services/customer.service';
import { AccountService } from '../services/account.service';
import { AuthService } from '../services/auth.service';
import { Avatar } from '../shared/avatar';
import { ConfirmDelete } from '../shared/confirm-delete';
import { accountLabel, accountPill, errorMessage } from '../shared/account-type';

interface CustomerRow extends Customer {
  accounts: Account[];
  total: number;
}

@Component({
  imports: [DatePipe, DecimalPipe, FormsModule, RouterLink, Avatar, ConfirmDelete],
  selector: 'app-customers',
  templateUrl: './customers.html',
  styleUrl: './customers.css',
})
export class Customers implements OnInit {
  private customerService = inject(CustomerService);
  private accountService = inject(AccountService);
  private router = inject(Router);
  protected readonly auth = inject(AuthService);

  protected readonly RequestStatus = RequestStatus;
  protected readonly label = accountLabel;
  protected readonly pill = accountPill;

  /** Paramètre d'URL ?id=… (lié automatiquement grâce à withComponentInputBinding) */
  id = input<string>();

  status = signal<RequestStatus>(RequestStatus.LOADING);
  errorMessage = signal('');
  rows = signal<CustomerRow[]>([]);
  search = signal('');
  selectedId = signal<number | null>(null);

  filtered = computed(() => {
    const q = this.search().trim().toLowerCase();
    return this.rows().filter((c) => !q || [c.name, c.email, String(c.id)].some((v) => v?.toLowerCase().includes(q)));
  });

  selected = computed(() => this.rows().find((c) => c.id === this.selectedId()) ?? null);

  constructor() {
    effect(() => {
      const id = this.id();
      if (id) this.selectedId.set(Number(id));
    });
  }

  ngOnInit() {
    this.load();
  }

  load() {
    this.status.set(RequestStatus.LOADING);
    forkJoin({
      customers: this.customerService.getCustomers(),
      accounts: this.accountService.getAccounts().pipe(catchError(() => of([] as Account[]))),
    }).subscribe({
      next: ({ customers, accounts }) => {
        this.rows.set(
          customers.map((c) => {
            const own = accounts.filter((a) => a.customerId === c.id);
            return { ...c, accounts: own, total: own.reduce((s, a) => s + (a.balance ?? 0), 0) };
          }),
        );
        this.status.set(RequestStatus.SUCCESS);
      },
      error: (err) => {
        this.errorMessage.set(errorMessage(err));
        this.status.set(RequestStatus.ERROR);
      },
    });
  }

  select(c: CustomerRow) {
    this.selectedId.set(c.id ?? null);
    // Garde la sélection dans l'URL pour pouvoir partager le lien
    this.router.navigate([], { queryParams: { id: c.id }, replaceUrl: true });
  }

  close() {
    this.selectedId.set(null);
    this.router.navigate([], { queryParams: {}, replaceUrl: true });
  }

  // ------------------------------------------------------------------
  // Nouveau client (fiche customer-service + compte Keycloak)
  // ------------------------------------------------------------------
  showCreate = signal(false);
  creating = signal(false);
  createError = signal('');
  notice = signal('');
  form = { name: '', email: '', username: '', password: '', createAccess: true };
  private usernameTouched = false;

  openCreate() {
    this.form = { name: '', email: '', username: '', password: '', createAccess: true };
    this.usernameTouched = false;
    this.createError.set('');
    this.showCreate.set(true);
  }

  /** Propose un identifiant à partir du nom tant que l'admin ne l'a pas modifié. */
  onNameChange(name: string) {
    this.form.name = name;
    if (!this.usernameTouched) {
      this.form.username = name
        .toLowerCase()
        .normalize('NFD')
        .replace(/[̀-ͯ]/g, '')
        .replace(/[^a-z0-9]+/g, '.')
        .replace(/^\.|\.$/g, '');
    }
  }

  onUsernameChange(value: string) {
    this.form.username = value;
    this.usernameTouched = true;
  }

  createCustomer() {
    const f = this.form;
    this.createError.set('');
    if (!f.name.trim() || !f.email.trim()) return this.createError.set('Le nom et l’e-mail sont obligatoires.');
    if (f.createAccess && (f.username.trim().length < 3 || f.password.length < 4)) {
      return this.createError.set('Identifiant (3 caractères min.) et mot de passe (4 caractères min.) obligatoires.');
    }

    this.creating.set(true);
    this.customerService.saveCustomer({ name: f.name.trim(), email: f.email.trim() }).subscribe({
      next: (customer) => {
        if (!f.createAccess) return this.afterCreate(customer, `Client « ${customer.name} » créé.`);
        this.customerService
          .createAccess(customer.id!, f.username.trim(), f.password)
          .subscribe({
            next: (user) => this.afterCreate(customer, `Client « ${customer.name} » créé · identifiant de connexion : ${user.username}`),
            error: (err) => {
              // La fiche existe déjà : on la garde et on explique ce qui manque
              this.afterCreate(customer, '');
              this.createError.set(`Client créé, mais l'accès n'a pas pu être créé : ${errorMessage(err)}`);
              this.showCreate.set(true);
              this.form.createAccess = true;
            },
          });
      },
      error: (err) => {
        this.creating.set(false);
        this.createError.set(errorMessage(err));
      },
    });
  }

  private afterCreate(customer: Customer, message: string) {
    this.creating.set(false);
    this.showCreate.set(false);
    this.notice.set(message);
    this.load();
    if (customer.id != null) {
      this.selectedId.set(customer.id);
      this.router.navigate([], { queryParams: { id: customer.id }, replaceUrl: true });
    }
  }

  // ------------------------------------------------------------------
  // Supprimer un client (administrateur)
  // ------------------------------------------------------------------
  toDelete = signal<CustomerRow | null>(null);
  deleting = signal(false);
  deleteError = signal('');

  askDelete(customer: CustomerRow) {
    this.deleteError.set('');
    this.toDelete.set(customer);
  }

  customerBlocked(customer: CustomerRow): string {
    const n = customer.accounts.length;
    return n ? `Ce client a encore ${n} compte${n > 1 ? 's' : ''}. Supprimez d'abord ses comptes, une fois leur solde à zéro.` : '';
  }

  deleteCustomer(customer: CustomerRow) {
    this.deleting.set(true);
    this.deleteError.set('');
    this.customerService.deleteCustomer(customer.id!).subscribe({
      next: () => {
        this.deleting.set(false);
        this.toDelete.set(null);
        this.close();
        this.notice.set(`Client « ${customer.name} » supprimé.`);
        this.load();
      },
      error: (err) => {
        this.deleting.set(false);
        this.deleteError.set(errorMessage(err));
      },
    });
  }

  // ------------------------------------------------------------------
  // Ouvrir un compte pour le client sélectionné
  // ------------------------------------------------------------------
  showOpenAccount = signal(false);
  openingAccount = signal(false);
  accountError = signal('');
  newAccount = { type: 'CURRENT-ACCOUNT', balance: 0 };

  toggleOpenAccount() {
    this.newAccount = { type: 'CURRENT-ACCOUNT', balance: 0 };
    this.accountError.set('');
    this.showOpenAccount.set(!this.showOpenAccount());
  }

  openAccount(customer: CustomerRow) {
    const balance = Number(this.newAccount.balance) || 0;
    if (balance < 0) return this.accountError.set('Le solde initial ne peut pas être négatif.');
    this.openingAccount.set(true);
    this.accountService.saveAccount({ type: this.newAccount.type, balance, customerId: customer.id }).subscribe({
      next: () => {
        this.openingAccount.set(false);
        this.showOpenAccount.set(false);
        this.notice.set(`Nouveau compte ${accountLabel(this.newAccount.type).toLowerCase()} ouvert pour ${customer.name}.`);
        this.load();
      },
      error: (err) => {
        this.openingAccount.set(false);
        this.accountError.set(errorMessage(err));
      },
    });
  }
}
