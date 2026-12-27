import { Component, inject, OnInit } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { AuthService } from '../services/auth.service';

/**
 * Route /login : envoie directement vers le formulaire de connexion de Keycloak (thème « ebank »,
 * voir docker/keycloak-theme) — Angular ne voit jamais le mot de passe.
 * Cette page ne reste affichée que si la connexion est impossible.
 */
@Component({
  selector: 'app-login',
  templateUrl: './login.html',
  styleUrl: './login.css',
})
export class Login implements OnInit {
  protected readonly auth = inject(AuthService);
  private route = inject(ActivatedRoute);

  ngOnInit() {
    if (this.auth.unavailable() || this.auth.noRole()) return;
    const redirect = this.route.snapshot.queryParamMap.get('redirect');
    this.auth.replaceWithLogin(redirect && redirect !== '/login' ? redirect : '/').catch(() => this.auth.unavailable.set(true));
  }

  retry() {
    location.reload();
  }
}
