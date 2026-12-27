import { Component, HostListener, input, output } from '@angular/core';

/** Fenêtre de confirmation d'une suppression définitive (le texte est fourni par la page). */
@Component({
  selector: 'app-confirm-delete',
  templateUrl: './confirm-delete.html',
})
export class ConfirmDelete {
  heading = input.required<string>();
  /** Raison qui empêche la suppression : la fenêtre l'explique et ne propose pas de confirmer. */
  blocked = input('');
  busy = input(false);
  error = input('');

  confirmed = output<void>();
  cancelled = output<void>();

  @HostListener('document:keydown.escape')
  cancel() {
    if (!this.busy()) this.cancelled.emit();
  }
}
