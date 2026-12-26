package ma.enset.security.ebankbot.security;

import io.modelcontextprotocol.client.transport.customizer.McpSyncHttpClientRequestCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Les outils MCP de customer-service et d'ebank-service exigent le rôle BOT : chaque requête des clients MCP
 * auto-configurés par Spring AI porte le token du compte de service du chatbot, renouvelé avant expiration.
 */
@Configuration
public class McpClientAuthConfig {

    @Bean
    McpSyncHttpClientRequestCustomizer mcpBearerTokenCustomizer(ServiceTokenProvider tokens) {
        return (builder, method, uri, body, context) ->
                builder.setHeader("Authorization", "Bearer " + tokens.token());
    }
}
