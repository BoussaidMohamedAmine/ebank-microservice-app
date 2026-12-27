package ma.enset.security.ebankbot.agents;

import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import ma.enset.security.ebankbot.credit.ConseillerCreditMcp;
import ma.enset.security.ebankbot.credit.CreditMcpGateway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/** Le modèle est simulé, mais l'appel MCP est réel (faux credit-service en HTTP). */
class EbankAiAgentTests {

    static class AccountTools {
        @Tool(description = "comptes")
        public String accounts() {
            return "";
        }
    }

    private final List<Prompt> received = new java.util.ArrayList<>();
    private final Deque<AssistantMessage> replies = new ArrayDeque<>();

    private final ChatModel model = new ChatModel() {
        @Override
        public ChatResponse call(Prompt prompt) {
            received.add(prompt);
            return new ChatResponse(List.of(new Generation(replies.isEmpty() ? new AssistantMessage("ok") : replies.poll())));
        }

        @Override
        public ToolCallingChatOptions getOptions() {
            return ToolCallingChatOptions.builder().build();
        }
    };

    private final ToolCallbackProvider accountTools =
            MethodToolCallbackProvider.builder().toolObjects(new AccountTools()).build();

    private FakeCreditMcpServer creditService;
    private EbankAiAgent agent;

    @BeforeEach
    void start() throws Exception {
        creditService = new FakeCreditMcpServer();
        JsonMapper json = JsonMapper.builder().build();
        CreditMcpGateway gateway = new CreditMcpGateway(creditService.url(), null, Tracer.NOOP, Propagator.NOOP, json);
        agent = new EbankAiAgent(ChatClient.builder(model), MessageWindowChatMemory.builder().build(), accountTools,
                new ConseillerCreditMcp(gateway, Tracer.NOOP, json));
    }

    @AfterEach
    void stop() {
        creditService.stop();
    }

    @Test
    void theAgentChoosesTheToolAndCreditServiceExecutesItThroughMcp() {
        replies.add(toolCall("{\"status\":\"ACCEPTED\"}"));
        String answer = agent.chatAsConseiller(new Prompt("donner moi les demandes accepter"), "web-1", "jeton-conseiller");
        assertEquals(1, received.size());
        assertEquals("searchCreditRequests", creditService.calledTool);
        assertEquals("ACCEPTED", creditService.arguments.path("status").asString());
        assertEquals("Bearer jeton-conseiller", creditService.authorization);
        assertEquals(FakeCreditMcpServer.ANSWER, answer);
    }

    @Test
    void theConseillerOnlyGetsTheConsultationTools() {
        agent.chatAsConseiller(new Prompt("bonjour"), "web-1", "jeton-conseiller");
        assertEquals(Set.of("accounts", "searchCreditRequests", "getCreditRequest"), toolNames());
        assertFalse(received.getLast().getContents().contains("jeton-conseiller"));
        assertTrue(received.getLast().getContents().contains("MAD"));
    }

    @Test
    void theDiscordBotNeverGetsTheCreditTools() {
        agent.chatAsConseiller(new Prompt("bonjour"), "web-1", "jeton-conseiller");
        agent.chat(new Prompt("demandes de crédit ?"), "discord-1");
        assertEquals(Set.of("accounts"), toolNames());
    }

    @Test
    void anAnswerFromMemoryIsNotAccepted() {
        replies.add(new AssistantMessage("La seule demande est CR-2026-000001."));
        replies.add(toolCall("{}"));
        assertEquals(FakeCreditMcpServer.ANSWER,
                agent.chatAsConseiller(new Prompt("liste des demandes"), "web-1", "jeton-conseiller"));
        replies.add(new AssistantMessage("Aucune demande."));
        replies.add(new AssistantMessage("Aucune demande."));
        assertTrue(agent.chatAsConseiller(new Prompt("et les refusées ?"), "web-1", "jeton-conseiller")
                .startsWith("Je n'ai pas réussi"));
    }

    @Test
    void theReferenceOfTheQuestionMayBeRepeated() {
        String explanation = "Pour accepter CR\u20112026\u2011000003, ouvrez l'écran « Demandes de crédit ».";
        replies.add(new AssistantMessage(explanation));
        assertEquals(explanation,
                agent.chatAsConseiller(new Prompt("accepte la demande CR-2026-000003"), "web-1", "jeton-conseiller"));
        assertEquals(1, received.size());
    }

    @Test
    void theAgentStillAnswersWhenCreditServiceIsStopped() {
        creditService.stop();
        assertEquals("ok", agent.chatAsConseiller(new Prompt("liste des clients"), "web-1", "jeton-conseiller"));
        replies.add(toolCall("{}"));
        assertTrue(agent.chatAsConseiller(new Prompt("liste des demandes"), "web-1", "jeton-conseiller").contains("indisponible"));
    }

    private static AssistantMessage toolCall(String arguments) {
        return AssistantMessage.builder().content("")
                .toolCalls(List.of(new AssistantMessage.ToolCall("1", "function", "searchCreditRequests", arguments))).build();
    }

    private Set<String> toolNames() {
        return ((ToolCallingChatOptions) received.getLast().getOptions()).getToolCallbacks().stream()
                .map(t -> t.getToolDefinition().name()).collect(Collectors.toSet());
    }
}
