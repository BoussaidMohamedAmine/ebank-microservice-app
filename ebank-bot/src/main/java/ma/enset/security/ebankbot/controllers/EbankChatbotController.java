package ma.enset.security.ebankbot.controllers;

import ma.enset.security.ebankbot.agents.EbankAiAgent;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class EbankChatbotController {

    private final EbankAiAgent ebankAiAgent;

    EbankChatbotController(EbankAiAgent ebankAiAgent) {
        this.ebankAiAgent = ebankAiAgent;
    }

    /** Réservé aux conseillers (voir SecurityConfig) ; chaque conversation ouverte dans Angular a sa propre mémoire. */
    @GetMapping(value = "/chat", produces = MediaType.TEXT_PLAIN_VALUE)
    public String chat(@RequestParam(name = "query", defaultValue = "Bonjour") Prompt query,
                       @RequestParam(name = "conversation", defaultValue = "") String conversation,
                       @AuthenticationPrincipal Jwt jwt) {
        // L'identifiant de l'utilisateur vient du token : personne ne peut lire la conversation d'un autre
        String conversationId = "web-" + jwt.getSubject()
                + (conversation.matches("[A-Za-z0-9-]{1,64}") ? "-" + conversation : "");
        return ebankAiAgent.chatAsConseiller(query, conversationId, jwt.getTokenValue());
    }
}
