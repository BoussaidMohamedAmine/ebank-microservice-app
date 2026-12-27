package ma.enset.security.ebankbot.credit;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.spec.McpSchema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.metadata.ToolMetadata;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Outils MCP de credit-service proposés à l'agent IA de l'assistant web.
 *
 * L'agent lit la question, choisit l'outil et ses filtres ; l'outil est exécuté par credit-service.
 * - Droits : la session MCP est ouverte avec le token du CONSEILLER connecté, et credit-service vérifie son rôle.
 *   Le modèle ne voit jamais ce token. Les bots Telegram et Discord ne reçoivent pas ces outils.
 * - Fiabilité : le texte de l'outil est affiché tel quel (returnDirect). Le modèle ne le recopie pas,
 *   il ne peut donc ni oublier une demande, ni déformer un nom ou un montant.
 * - Observabilité : chaque appel est écrit dans les journaux et forme une span « mcp … » dans Zipkin.
 */
@Component
public class ConseillerCreditMcp {

    private static final Logger log = LoggerFactory.getLogger(ConseillerCreditMcp.class);

    /** credit-service expose aussi les outils des conversations Telegram : ils ne concernent pas le conseiller. */
    private static final Set<String> TOOLS = Set.of("searchCreditRequests", "getCreditRequest");

    static final String UNAVAILABLE = "Le service de crédit est momentanément indisponible. Réessayez dans quelques instants.";

    private final CreditMcpGateway gateway;
    private final Tracer tracer;
    private final JsonMapper json;

    public ConseillerCreditMcp(CreditMcpGateway gateway, Tracer tracer, JsonMapper json) {
        this.gateway = gateway;
        this.tracer = tracer;
        this.json = json;
    }

    /** Ouvre une session MCP au nom du conseiller et découvre les outils que credit-service lui propose. */
    public Session open(String token) {
        McpSyncClient client = gateway.newClient(() -> token);
        try {
            client.initialize();
            List<ToolCallback> tools = client.listTools().tools().stream()
                    .filter(t -> TOOLS.contains(t.name()))
                    .map(t -> (ToolCallback) new McpTool(client, t.name(), t.description(), json.writeValueAsString(t.inputSchema())))
                    .toList();
            return new Session(client, tools);
        } catch (RuntimeException e) {
            // L'agent doit pouvoir répondre sur les clients et les comptes même si credit-service est arrêté
            log.error("credit-service injoignable : l'agent ne pourra pas consulter les demandes de crédit", e);
            client.close();
            return new Session(null, List.of(new McpTool(null, "searchCreditRequests",
                    "Liste les demandes de crédit des clients", "{\"type\":\"object\",\"properties\":{}}")));
        }
    }

    /** Outils disponibles pendant une question ; à fermer ensuite. */
    public record Session(McpSyncClient client, List<ToolCallback> tools) implements AutoCloseable {

        /** true si l'agent a appelé un de ces outils depuis l'ouverture de la session. */
        public boolean used() {
            return tools.stream().anyMatch(t -> ((McpTool) t).called);
        }

        @Override
        public void close() {
            if (client != null) client.close();
        }
    }

    /** Un outil MCP tel que le voit l'agent : nom, description et paramètres viennent de credit-service. */
    private final class McpTool implements ToolCallback {

        private final McpSyncClient client;
        private final ToolDefinition definition;
        private volatile boolean called;

        private McpTool(McpSyncClient client, String name, String description, String inputSchema) {
            this.client = client;
            this.definition = ToolDefinition.builder().name(name).description(description).inputSchema(inputSchema).build();
        }

        @Override
        public ToolDefinition getToolDefinition() {
            return definition;
        }

        @Override
        public ToolMetadata getToolMetadata() {
            return ToolMetadata.builder().returnDirect(true).build();
        }

        @Override
        public String call(String arguments) {
            called = true;
            if (client == null) return UNAVAILABLE;
            Span span = tracer.nextSpan().name("mcp " + definition.name())
                    .tag("mcp.tool", definition.name()).tag("mcp.arguments", arguments).start();
            log.info("L'agent IA appelle l'outil MCP {} de credit-service avec {} (traceId={})",
                    definition.name(), arguments, span.context().traceId());
            try (Tracer.SpanInScope ignored = tracer.withSpan(span)) {
                Map<String, Object> args = arguments.isBlank() ? Map.of()
                        : json.readValue(arguments, new TypeReference<Map<String, Object>>() { });
                McpSchema.CallToolResult result = client.callTool(new McpSchema.CallToolRequest(definition.name(), args));
                String text = result.content().stream()
                        .filter(c -> c instanceof McpSchema.TextContent)
                        .map(c -> ((McpSchema.TextContent) c).text())
                        .collect(Collectors.joining("\n"));
                if (Boolean.TRUE.equals(result.isError())) {
                    span.tag("mcp.error", text);
                    log.warn("L'outil MCP {} a refusé l'appel : {}", definition.name(), text);
                    return "La consultation des demandes de crédit a échoué : " + CreditMcpGateway.cleanError(text);
                }
                return text;
            } catch (RuntimeException e) {
                span.error(e);
                log.error("Appel de l'outil MCP {} en échec", definition.name(), e);
                return UNAVAILABLE;
            } finally {
                span.end();
            }
        }
    }
}
