package ma.enset.security.ebankbot.agents;
import ma.enset.security.ebankbot.credit.ConseillerCreditMcp;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class EbankAiAgent {

    private static final Logger log = LoggerFactory.getLogger(EbankAiAgent.class);

    /** Une référence de demande (le modèle écrit parfois un tiret insécable), ou l'affirmation qu'il n'y en a aucune. */
    private static final Pattern CREDIT_REQUESTS =
            Pattern.compile("CR[-\\u2011]\\d{4}[-\\u2011]\\d+|aucune demande", Pattern.CASE_INSENSITIVE);

    private final ChatClient chatClient;
    private final ConseillerCreditMcp creditMcp;

    public EbankAiAgent(ChatClient.Builder builder,
                        ChatMemory chatMemory,
                        ToolCallbackProvider tools,
                        ConseillerCreditMcp creditMcp) {
        this.creditMcp = creditMcp;
        this.chatClient = builder
                .defaultSystem("""
                        Tu es l'assistant d'une banque. Tu réponds aux questions sur les
                        clients, les comptes bancaires et les demandes de crédit en utilisant
                        les outils disponibles.
                        
                        Règles :
                        - Utilise toujours les outils pour obtenir les données. Ne devine jamais.
                        - N'invente JAMAIS un identifiant. Si tu n'as pas l'ID d'un client,
                          récupère d'abord la liste des clients et trouve son ID.
                        - Pour les comptes d'un client donné par son nom : 1) liste les clients,
                          2) trouve son ID, 3) appelle l'outil des comptes avec cet ID.
                        - Les données changent : rappelle l'outil à chaque question, ne réponds jamais
                          à partir d'une réponse précédente de la conversation.
                        - Pour les demandes de crédit, tu peux seulement les CONSULTER. Accepter ou
                          refuser une demande se fait dans l'écran « Demandes de crédit ».
                        - Tous les montants et les soldes sont en dirhams marocains : écris « MAD »,
                          jamais « € » ni une autre devise.
                        - Si, après avoir utilisé les outils, tu ne trouves rien, dis-le clairement.
                        - Réponds dans la langue de l'utilisateur.
                        """)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .defaultTools(tools)   // voir la note ci-dessous
                .build();
    }

    /**
     * Assistant web : l'agent dispose en plus des outils MCP de credit-service, ouverts avec le token du conseiller.
     * C'est le modèle qui comprend la question et choisit l'outil ; aucune réponse n'est donnée sans lui.
     */
    public String chatAsConseiller(Prompt query, String conversationId, String token) {
        try (ConseillerCreditMcp.Session credit = creditMcp.open(token)) {
            String answer = ask(query, conversationId, credit.tools());
            if (credit.used() || !citesCreditRequests(answer, query)) return answer;
            // Des demandes citées sans avoir appelé l'outil viennent de la mémoire (ou sont inventées) : l'agent recommence
            log.warn("L'agent a cité des demandes de crédit sans appeler l'outil MCP : nouvelle tentative");
            answer = ask(new Prompt(query.getContents() + "\n\n(Appelle l'outil searchCreditRequests : les demandes ont pu changer.)"),
                    conversationId, credit.tools());
            return credit.used() || !citesCreditRequests(answer, query) ? answer
                    : "Je n'ai pas réussi à relire les demandes de crédit. Reposez la question, s'il vous plaît.";
        }
    }

    private String ask(Prompt query, String conversationId, List<ToolCallback> tools) {
        return chatClient.prompt(query)
                .tools(tools)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId))
                .call()
                .content();
    }

    /** Reprendre la référence écrite par le conseiller dans sa question n'est pas citer une demande de mémoire. */
    private static boolean citesCreditRequests(String answer, Prompt question) {
        return answer != null && CREDIT_REQUESTS.matcher(answer).results()
                .map(m -> m.group().replace('\u2011', '-').toUpperCase(Locale.ROOT))
                .anyMatch(cited -> !question.getContents().toUpperCase(Locale.ROOT).contains(cited));
    }

    /** Sans utilisateur authentifié (bot Discord) : pas d'accès aux demandes de crédit. */
    public String chat(Prompt query, String conversationId) {
        return chatClient.prompt(query)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId))
                .call()
                .content();
    }
}
