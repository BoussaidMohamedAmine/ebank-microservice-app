import { Component, inject } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { AuthService } from '../services/auth.service';

/**
 * Page d'accueil non connectée : la saisie de l'identifiant et du mot de passe se fait
 * sur la page de Keycloak (OpenID Connect) — Angular ne voit jamais le mot de passe.
 */
@Component({
  selector: 'app-login',
  templateUrl: './login.html',
  styleUrl: './login.css',
})
export class Login {
  protected readonly auth = inject(AuthService);
  private route = inject(ActivatedRoute);

  expired = this.route.snapshot.queryParamMap.has('expired');

  readonly demoAccounts = [
    { label: 'Conseiller', icon: 'bi-shield-lock', username: 'conseiller', password: 'conseiller123' },
    { label: 'Client · Amine', icon: 'bi-person', username: 'amine', password: '1234' },
    { label: 'Client · Mohammed', icon: 'bi-person', username: 'mohammed', password: '1234' },
  ];

  signIn() {
    const redirect = this.route.snapshot.queryParamMap.get('redirect');
    this.auth.login(redirect && redirect !== '/login' ? redirect : '/');
  }
}
