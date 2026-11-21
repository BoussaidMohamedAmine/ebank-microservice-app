import { Component, ElementRef, inject, signal, viewChild } from '@angular/core';
import { DatePipe } from '@angular/common';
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

  readonly suggestions = [
    { icon: 'bi-people', title: 'Liste des clients', prompt: 'Donne-moi la liste des clients' },
    { icon: 'bi-wallet2', title: 'Comptes d’un client', prompt: 'Quels sont les comptes bancaires de Amine ?' },
    { icon: 'bi-cash-stack', title: 'Solde total', prompt: 'Quel est le solde total des comptes de Mohammed ?' },
    { icon: 'bi-piggy-bank', title: 'Comptes épargne', prompt: 'Liste tous les comptes épargne avec leur solde' },
  ];

  send(text = this.query) {
    const question = text.trim();
    if (!question || this.loading()) return;
    this.push({ from: 'user', content: question, at: new Date() });
    this.query = '';
    this.loading.set(true);

    this.chatService.ask(question).subscribe({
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

  reset() {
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
