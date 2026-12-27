package ma.ebank.app.ebankservice.security;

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
 * Règles d'accès d'ebank-service (tokens Keycloak) :
 * - CONSEILLER : CONSULTATION (tous les comptes, toutes les opérations) + ouverture de compte ; aucune opération
 * - ADMIN : en plus, suppression d'un compte au solde nul
 * - CLIENT : ses comptes, ses opérations, et crédit/débit/virement depuis SES comptes uniquement
 *   (propriété vérifiée dans les controllers)
 * - BOT (compte de service du chatbot) : outils MCP uniquement
 */
@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(h -> h.frameOptions(f -> f.sameOrigin())) // console H2
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/**", "/swagger-ui/**", "/swagger-ui.html",
                                "/v3/api-docs/**", "/h2-console/**").permitAll()
                        // Outils MCP : réservés au compte de service du chatbot (client_credentials, rôle BOT)
                        .requestMatchers("/mcp/**").hasRole("BOT")
                        .requestMatchers(HttpMethod.GET, "/accounts/{id}", "/accounts/{id}/operations",
                                "/accounts/customer/{id}", "/me/**").authenticated()
                        // Opérations : réservées aux clients (sur leurs propres comptes, vérifié dans le controller)
                        .requestMatchers(HttpMethod.POST, "/accounts/{id}/credit", "/accounts/{id}/debit",
                                "/accounts/transfer").hasRole("CLIENT")
                        // Suppression d'un compte : administrateur
                        .requestMatchers(HttpMethod.DELETE, "/accounts/{id}").hasRole("ADMIN")
                        // Tout le reste (consultation globale, création de compte) : conseiller
                        .anyRequest().hasRole("CONSEILLER"))
                .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(KeycloakJwt.converter())))
                .build();
    }

    @Bean
    JwtDecoder jwtDecoder(@Value("${keycloak.jwk-set-uri}") String jwkSetUri,
                          @Value("${keycloak.issuers}") String issuers) {
        return KeycloakJwt.decoder(jwkSetUri, issuers);
    }
}
