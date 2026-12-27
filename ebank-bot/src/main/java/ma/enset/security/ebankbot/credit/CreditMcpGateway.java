package ma.enset.security.ebankbot.credit;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema;
import ma.enset.security.ebankbot.security.ServiceTokenProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.Map;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Appel des outils MCP des conversations Telegram, depuis le CODE du bot (jamais choisi librement par l'IA).
 *
 * - Authentification : token Keycloak du compte de service "ebank-bot" (rôle BOT), ajouté à chaque requête MCP.
 * - Identité du client : seul le chatId de la conversation est transmis ; credit-service retrouve le client
 *   grâce à la liaison Telegram faite depuis Angular.
 * - Observabilité : l'appel est une "span" Micrometer ; le contexte de trace est propagé dans les en-têtes HTTP,
 *   ce qui permet de suivre un dépôt du chatbot jusqu'au service de crédit dans Zipkin.
 * - Une session MCP neuve par appel : pas de session périmée si credit-service redémarre.
 */
@Component
public class CreditMcpGateway {

    private static final Logger log = LoggerFactory.getLogger(CreditMcpGateway.class);

    /** Le service de crédit ne répond pas (arrêté, réseau…) : le client doit être prévenu clairement. */
    public static class CreditServiceUnavailableException extends RuntimeException {
        private final String traceId;
        private final boolean outcomeUnknown;

        CreditServiceUnavailableException(String traceId, boolean outcomeUnknown, Throwable cause) {
            super("Service de crédit indisponible", cause);
            this.traceId = traceId;
            this.outcomeUnknown = outcomeUnknown;
        }

        /**
         * true si l'outil a été appelé mais que la réponse n'est pas arrivée (délai dépassé, coupure) :
         * l'opération a pu être enregistrée. false si le service n'a pas pu être joint : rien n'a été fait.
         */
        public boolean outcomeUnknown() {
            return outcomeUnknown;
        }

        public String traceId() {
            return traceId;
        }
    }

    /** Erreur métier renvoyée par l'outil (code invalide, montant hors limites, conversation non liée…). */
    public static class CreditToolException extends RuntimeException {
        CreditToolException(String message) {
            super(message);
        }
    }

    private final String baseUrl;
    private final ServiceTokenProvider tokens;
    private final Tracer tracer;
    private final Propagator propagator;
    private final JsonMapper json;

    public CreditMcpGateway(@Value("${credit.mcp.url}") String baseUrl, ServiceTokenProvider tokens,
                            Tracer tracer, Propagator propagator, JsonMapper json) {
        this.baseUrl = baseUrl;
        this.tokens = tokens;
        this.tracer = tracer;
        this.propagator = propagator;
        this.json = json;
    }

    public JsonNode linkTelegramAccount(String code, long chatId, String telegramUsername) {
        return call("linkTelegramAccount", Map.of("code", code, "chatId", chatId,
                "telegramUsername", telegramUsername == null ? "" : telegramUsername));
    }

    public JsonNode getTelegramIdentity(long chatId) {
        return call("getTelegramIdentity", Map.of("chatId", chatId));
    }

    public JsonNode submitCreditRequest(long chatId, double amount, int durationMonths) {
        return call("submitCreditRequest", Map.of("chatId", chatId, "amount", amount, "durationMonths", durationMonths));
    }

    public JsonNode listMyCreditRequests(long chatId) {
        return call("listMyCreditRequests", Map.of("chatId", chatId));
    }

    private JsonNode call(String tool, Map<String, Object> args) {
        Span span = tracer.nextSpan().name("mcp " + tool).tag("mcp.tool", tool).tag("telegram.chat_id", String.valueOf(args.get("chatId"))).start();
        String traceId = span.context().traceId();
        try (Tracer.SpanInScope ignored = tracer.withSpan(span)) {
            McpSchema.CallToolResult result;
            boolean toolCalled = false;
            try (McpSyncClient client = newClient(tokens::token)) {
                client.initialize();
                toolCalled = true;
                result = client.callTool(new McpSchema.CallToolRequest(tool, args));
            } catch (RuntimeException e) {
                span.error(e);
                log.error("Appel MCP {} en échec : {} (traceId={})", tool,
                        toolCalled ? "réponse non reçue" : "credit-service injoignable", traceId, e);
                throw new CreditServiceUnavailableException(traceId, toolCalled, e);
            }
            String text = result.content().stream()
                    .filter(c -> c instanceof McpSchema.TextContent)
                    .map(c -> ((McpSchema.TextContent) c).text())
                    .collect(Collectors.joining("\n"));
            if (Boolean.TRUE.equals(result.isError())) {
                span.tag("mcp.error", text);
                throw new CreditToolException(cleanError(text));
            }
            return json.readTree(text.isBlank() ? "{}" : text);
        } finally {
            span.end();
        }
    }

    /** Session MCP avec credit-service ; le token décide des outils autorisés (compte de service ou conseiller). */
    McpSyncClient newClient(Supplier<String> token) {
        HttpClientStreamableHttpTransport transport = HttpClientStreamableHttpTransport.builder(baseUrl)
                .endpoint("/mcp")
                .connectTimeout(Duration.ofSeconds(3))
                .httpRequestCustomizer((builder, method, uri, body, context) -> {
                    builder.header("Authorization", "Bearer " + token.get());
                    // Propagation du contexte de trace (en-tête W3C traceparent)
                    if (tracer.currentSpan() != null) {
                        propagator.inject(tracer.currentSpan().context(), builder, (b, k, v) -> b.header(k, v));
                    }
                })
                .build();
        return McpClient.sync(transport)
                .requestTimeout(Duration.ofSeconds(15))
                .initializationTimeout(Duration.ofSeconds(10))
                .build();
    }

    /** Message technique renvoyé par le serveur MCP, parfois répété : 400 BAD_REQUEST "message utile" */
    private static final Pattern HTTP_ERROR = Pattern.compile("\\d{3} [A-Z_]+ \"(.*?)\"\\s*(?:\\R|$)", Pattern.DOTALL);

    /** On ne garde que la partie utile au client. */
    static String cleanError(String text) {
        if (text == null || text.isBlank()) return "Opération refusée par le service de crédit";
        Matcher error = HTTP_ERROR.matcher(text);
        return error.find() ? error.group(1).trim() : text.trim();
    }
}
