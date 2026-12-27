package ma.ebank.app.creditservice.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Droits appliqués côté serveur (tokens Keycloak) :
 * - CLIENT     : déposer une demande, consulter SES demandes, lier son Telegram
 * - CONSEILLER : consulter et traiter toutes les demandes, tableau de bord, événements
 * - ADMIN      : en plus, vérification et nettoyage avant la suppression d'un client
 * - BOT        : outils MCP des conversations Telegram (compte de service du chatbot, client_credentials)
 * L'ordre compte : la première règle qui correspond s'applique.
 */
@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(h -> h.frameOptions(f -> f.sameOrigin()))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/**", "/h2-console/**").permitAll()
                        // Outils MCP : le compte de service du chatbot (Telegram) ou un conseiller connecté (assistant web).
                        // Chaque outil vérifie ensuite son propre rôle : aucun des deux n'a accès aux outils de l'autre.
                        .requestMatchers("/mcp/**").hasAnyRole("BOT", "CONSEILLER")
                        // Client
                        .requestMatchers(HttpMethod.POST, "/credits").hasRole("CLIENT")
                        .requestMatchers(HttpMethod.GET, "/credits/me").hasRole("CLIENT")
                        .requestMatchers("/telegram/**").hasRole("CLIENT")
                        // Suppression d'un client (appelé par customer-service avec le token de l'administrateur)
                        .requestMatchers(HttpMethod.DELETE, "/credits/customers/{customerId}").hasRole("ADMIN")
                        // Conseiller (avant la règle générique /credits/{reference})
                        .requestMatchers(HttpMethod.GET, "/credits", "/credits/stats").hasRole("CONSEILLER")
                        .requestMatchers("/credits/events/**", "/credits/*/events", "/credits/*/decision").hasRole("CONSEILLER")
                        // Une demande précise : le conseiller, ou son propriétaire (vérifié dans le controller)
                        .requestMatchers(HttpMethod.GET, "/credits/{reference}").hasAnyRole("CLIENT", "CONSEILLER")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(KeycloakJwt.converter())))
                .build();
    }

    @Bean
    JwtDecoder jwtDecoder(@Value("${keycloak.jwk-set-uri}") String jwkSetUri,
                          @Value("${keycloak.issuers}") String issuers) {
        return KeycloakJwt.decoder(jwkSetUri, issuers);
    }
}
