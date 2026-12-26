package ma.ebank.app.ebankservice.security;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * customer-service est sécurisé : chaque appel Feign doit porter un token Keycloak.
 * - Appel déclenché par un utilisateur : on relaie SON token (ses droits s'appliquent).
 * - Appel interne (données de démo) ou outil MCP de l'agent IA (token du bot, rôle BOT, sans droit
 *   sur les fiches clients) : on utilise le token de service de ebank-service
 *   (client_credentials, rôle CONSEILLER).
 */
@Configuration
public class FeignAuthConfig {

    @Bean
    RequestInterceptor bearerTokenInterceptor(ServiceTokenProvider serviceToken) {
        return template -> {
            String incoming = null;
            if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs
                    && !attrs.getRequest().getRequestURI().startsWith("/mcp")) {
                incoming = attrs.getRequest().getHeader(HttpHeaders.AUTHORIZATION);
            }
            template.header(HttpHeaders.AUTHORIZATION, incoming != null ? incoming : "Bearer " + serviceToken.token());
        };
    }
}
