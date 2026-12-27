package ma.ebank.app.customerservice.security;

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
 * customer-service est un "resource server" OAuth 2.0 : il vérifie les tokens émis par Keycloak.
 * - CONSEILLER : liste, création des clients et de leurs accès Keycloak
 * - ADMIN : en plus, suppression d'un client
 * - CLIENT : lecture de SA fiche (vérifiée dans le controller)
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
                        // Santé, documentation
                        .requestMatchers("/actuator/**", "/swagger-ui/**", "/swagger-ui.html",
                                "/v3/api-docs/**", "/h2-console/**").permitAll()
                        // Outils MCP : réservés au compte de service du chatbot (client_credentials, rôle BOT)
                        .requestMatchers("/mcp/**").hasRole("BOT")
                        // Un client peut lire SA fiche (vérifié dans le controller)
                        .requestMatchers(HttpMethod.GET, "/customers/{id}").authenticated()
                        // Suppression d'un client : administrateur
                        .requestMatchers(HttpMethod.DELETE, "/customers/{id}").hasRole("ADMIN")
                        // Tout le reste (liste, création, accès) : conseiller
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
