import { Component, ElementRef, inject, signal, viewChild } from '@angular/core';
import { DatePipe } from '@angular/common';
import { Subscription } from 'rxjs';
import { FormsModule } from '@angular/forms';
import { ChatService } from '../services/chat.service';
import { MarkdownPipe } from '../shared/markdown.pipe';
import { errorMessage } from '../shared/account-type';

interface Message {
  from: 'user' | 'bot';
  content: string;
  at: Date;
  error?: boolean;
}

function newConversationId(): string {
  return `${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;
}

@Component({
  imports: [FormsModule, DatePipe, MarkdownPipe],
  selector: 'app-chat',
  templateUrl: './chat.html',
  styleUrl: './chat.css',
})
export class Chat {
  private chatService = inject(ChatService);
  private scroller = viewChild<ElementRef<HTMLElement>>('scroller');

  query = '';
  messages = signal<Message[]>([]);
  loading = signal(false);

  private conversation = newConversationId();
  private pending?: Subscription;

  readonly suggestions = [
    { icon: 'bi-people', title: 'Liste des clients', prompt: 'Donne-moi la liste des clients' },
    { icon: 'bi-wallet2', title: 'Comptes par client', prompt: 'Combien de comptes bancaires possède chaque client ?' },
    { icon: 'bi-cash-stack', title: 'Solde total', prompt: 'Quel est le solde total de tous les comptes ?' },
    { icon: 'bi-piggy-bank', title: 'Comptes épargne', prompt: 'Liste tous les comptes épargne avec leur solde' },
    { icon: 'bi-cash-coin', title: 'Demandes de crédit', prompt: 'Donne-moi la liste des demandes de crédit' },
    { icon: 'bi-hourglass-split', title: 'Crédits en attente', prompt: 'Quelles demandes de crédit sont en attente ?' },
    { icon: 'bi-check-circle', title: 'Crédits acceptés', prompt: 'Quelles demandes de crédit sont acceptées ?' },
    { icon: 'bi-x-circle', title: 'Crédits refusés', prompt: 'Quelles demandes de crédit sont refusées ?' },
  ];

  send(text = this.query) {
    const question = text.trim();
    if (!question || this.loading()) return;
    this.push({ from: 'user', content: question, at: new Date() });
    this.query = '';
    this.loading.set(true);

    this.pending = this.chatService.ask(question, this.conversation).subscribe({
      next: (answer) => {
        this.push({ from: 'bot', content: answer, at: new Date() });
        this.loading.set(false);
      },
      error: (err) => {
        this.push({ from: 'bot', content: errorMessage(err), at: new Date(), error: true });
        this.loading.set(false);
      },
    });
  }

  /** Nouvelle conversation : l'assistant oublie aussi les échanges précédents, et une réponse en cours est ignorée. */
  reset() {
    this.pending?.unsubscribe();
    this.loading.set(false);
    this.conversation = newConversationId();
    this.messages.set([]);
  }

  onKeydown(e: KeyboardEvent) {
    // Entrée = envoyer, Maj+Entrée = nouvelle ligne
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault();
      this.send();
    }
  }

  private push(m: Message) {
    this.messages.update((list) => [...list, m]);
    setTimeout(() => {
      const el = this.scroller()?.nativeElement;
      el?.scrollTo({ top: el.scrollHeight, behavior: 'smooth' });
    });
  }
}
