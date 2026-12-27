package ma.enset.security.ebankbot.agents;

import com.sun.net.httpserver.HttpServer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/** Le strict nécessaire du protocole MCP (streamable HTTP) pour remplacer credit-service dans les tests. */
class FakeCreditMcpServer {

    static final String ANSWER = "**Demandes de crédit : 1**\n\n1. **CR-2026-000001** · amine";

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final HttpServer server;
    volatile String calledTool;
    volatile JsonNode arguments;
    volatile String authorization;

    FakeCreditMcpServer() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/mcp", exchange -> {
            if (!"POST".equals(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1);
                exchange.close();
                return;
            }
            JsonNode request = JSON.readTree(exchange.getRequestBody().readAllBytes());
            Object result = switch (request.path("method").asString("")) {
                case "initialize" -> Map.of("protocolVersion", request.path("params").path("protocolVersion").asString(),
                        "capabilities", Map.of("tools", Map.of()), "serverInfo", Map.of("name", "credit-service", "version", "1"));
                case "tools/list" -> Map.of("tools", List.of(tool("searchCreditRequests"), tool("getCreditRequest"),
                        tool("submitCreditRequest")));
                case "tools/call" -> {
                    calledTool = request.path("params").path("name").asString();
                    arguments = request.path("params").path("arguments");
                    authorization = exchange.getRequestHeaders().getFirst("Authorization");
                    yield Map.of("content", List.of(Map.of("type", "text", "text", ANSWER)), "isError", false);
                }
                default -> null;
            };
            if (result == null) {
                exchange.sendResponseHeaders(202, -1);
            } else {
                byte[] body = JSON.writeValueAsString(Map.of("jsonrpc", "2.0", "id", request.path("id"), "result", result))
                        .getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            }
            exchange.close();
        });
        server.start();
    }

    String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    void stop() {
        server.stop(0);
    }

    private static Map<String, Object> tool(String name) {
        return Map.of("name", name, "description", name, "inputSchema", Map.of("type", "object", "properties", Map.of()));
    }
}
