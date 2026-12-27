package ma.ebank.app.creditservice.mcp;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema;
import ma.ebank.app.creditservice.entities.Channel;
import ma.ebank.app.creditservice.entities.CreditRequest;
import ma.ebank.app.creditservice.entities.CreditStatus;
import ma.ebank.app.creditservice.repository.CreditRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Appels MCP réels, en HTTP : on vérifie les droits de chaque rôle et la liste rendue à l'assistant. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "eureka.client.enabled=false", "spring.cloud.discovery.enabled=false",
        "management.tracing.sampling.probability=0", "app.outbox.delay-ms=3600000"})
class ConseillerCreditMcpToolsTests {

    /** Faux Keycloak : le token est directement le nom du rôle. */
    @TestConfiguration
    static class FakeKeycloak {
        @Bean
        @Primary
        JwtDecoder testDecoder() {
            return token -> Jwt.withTokenValue(token).header("alg", "none").subject(token)
                    .claim("preferred_username", token.toLowerCase())
                    .claim("realm_access", Map.of("roles", List.of(token)))
                    .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();
        }
    }

    @LocalServerPort
    private int port;
    @Autowired
    private CreditRequestRepository repository;

    @BeforeEach
    void data() {
        repository.deleteAll();
        save("CR-2026-000001", "amine boussaid", 1000, Channel.WEB, CreditStatus.ACCEPTED, "2026-12-27T10:34:00Z");
        save("CR-2026-000002", "amine boussaid", 5000, Channel.WEB, CreditStatus.ACCEPTED, "2026-12-27T11:06:00Z");
        save("CR-2026-000003", "Zoé Alami", 50000, Channel.TELEGRAM, CreditStatus.PENDING, "2026-12-27T12:00:00Z");
    }

    @Test
    void theConseillerGetsEveryRequest() {
        String text = text(call("CONSEILLER", "searchCreditRequests", Map.of()));
        assertTrue(text.startsWith("**Demandes de crédit : 3**\nEn attente : 1 · Acceptées : 2 · Refusées : 0"), text);
        assertTrue(text.contains("1. **CR-2026-000003** · Zoé Alami (client n° 1)\n  - Montant : 50 000,00 MAD sur 12 mois"), text);
        assertTrue(text.contains("CR-2026-000001") && text.contains("CR-2026-000002"), text);
    }

    @Test
    void theFiltersAreApplied() {
        String accepted = text(call("CONSEILLER", "searchCreditRequests", Map.of("status", "ACCEPTED")));
        assertTrue(accepted.startsWith("**Demandes de crédit acceptées : 2**"), accepted);
        assertFalse(accepted.contains("CR-2026-000003"), accepted);
        assertTrue(text(call("CONSEILLER", "searchCreditRequests", Map.of("status", "refusées"))).contains("Aucune demande ne correspond"));
        assertTrue(text(call("CONSEILLER", "searchCreditRequests", Map.of("customerName", "alami zoe", "channel", "telegram")))
                .startsWith("**Demandes de crédit via Telegram pour « alami zoe » : 1**"));
        assertTrue(text(call("CONSEILLER", "searchCreditRequests", Map.of("status", "archivée"))).startsWith("Je n'ai pas compris"));
    }

    @Test
    void oneRequestIsFoundByReference() {
        assertTrue(text(call("CONSEILLER", "getCreditRequest", Map.of("reference", "cr-2026-000002"))).contains("5 000,00 MAD"));
        assertTrue(text(call("CONSEILLER", "getCreditRequest", Map.of("reference", "CR-2026-999999"))).startsWith("Aucune demande"));
    }

    /** Le compte de service utilisé par le bot Telegram ne peut pas lire les demandes de tous les clients. */
    @Test
    void theTelegramBotCannotReadEveryRequest() {
        for (Map.Entry<String, Map<String, Object>> tool : Map.of(
                "searchCreditRequests", Map.<String, Object>of(),
                "getCreditRequest", Map.<String, Object>of("reference", "CR-2026-000001")).entrySet()) {
            McpSchema.CallToolResult result = call("BOT", tool.getKey(), tool.getValue());
            assertEquals(Boolean.TRUE, result.isError());
            assertFalse(text(result).contains("boussaid"), text(result));
        }
    }

    /** À l'inverse, un conseiller ne peut pas agir au nom d'une conversation Telegram. */
    @Test
    void theConseillerCannotUseTheTelegramTools() {
        for (String tool : List.of("submitCreditRequest", "listMyCreditRequests", "getTelegramIdentity", "linkTelegramAccount")) {
            McpSchema.CallToolResult result = call("CONSEILLER", tool,
                    Map.of("chatId", 1, "amount", 5000, "durationMonths", 12, "code", "x"));
            assertEquals(Boolean.TRUE, result.isError(), tool);
            assertTrue(text(result).contains("Accès refusé"), text(result));
        }
        assertEquals(3, repository.count());
    }

    @Test
    void theTelegramToolsStillWorkForTheBot() {
        assertEquals("{\"linked\":false}", text(call("BOT", "getTelegramIdentity", Map.of("chatId", 1))).replace(" ", ""));
    }

    @Test
    void aClientCannotReachTheMcpServer() {
        assertThrows(RuntimeException.class, () -> call("CLIENT", "searchCreditRequests", Map.of()));
    }

    @Test
    void theStatusIsUnderstoodInCodeOrInFrench() {
        assertEquals(EnumSet.allOf(CreditStatus.class), ConseillerCreditMcpTools.statuses("null"));
        assertEquals(EnumSet.allOf(CreditStatus.class), ConseillerCreditMcpTools.statuses("toutes"));
        assertEquals(EnumSet.of(CreditStatus.PENDING), ConseillerCreditMcpTools.statuses("en attente"));
        assertEquals(EnumSet.of(CreditStatus.ACCEPTED, CreditStatus.REJECTED), ConseillerCreditMcpTools.statuses("ACCEPTED,REJECTED"));
    }

    private McpSchema.CallToolResult call(String token, String tool, Map<String, Object> args) {
        HttpClientStreamableHttpTransport transport = HttpClientStreamableHttpTransport.builder("http://localhost:" + port)
                .endpoint("/mcp")
                .httpRequestCustomizer((builder, method, uri, body, context) -> builder.header("Authorization", "Bearer " + token))
                .build();
        try (McpSyncClient client = McpClient.sync(transport).build()) {
            client.initialize();
            return client.callTool(new McpSchema.CallToolRequest(tool, args));
        }
    }

    private static String text(McpSchema.CallToolResult result) {
        return ((McpSchema.TextContent) result.content().getFirst()).text();
    }

    private void save(String reference, String name, double amount, Channel channel, CreditStatus status, String createdAt) {
        boolean decided = status != CreditStatus.PENDING;
        repository.save(CreditRequest.builder().reference(reference).customerId(1L).customerName(name).amount(amount)
                .durationMonths(12).channel(channel).status(status).createdAt(Instant.parse(createdAt))
                .decidedBy(decided ? "admin" : null).decidedAt(decided ? Instant.parse(createdAt) : null)
                .decisionReason(decided ? "Votre demande est acceptée" : null).build());
    }
}
