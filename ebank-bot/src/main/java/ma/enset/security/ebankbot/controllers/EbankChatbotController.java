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

    /** Réservé aux administrateurs ; chaque utilisateur a sa propre mémoire de conversation. */
    @GetMapping(value = "/chat", produces = MediaType.TEXT_PLAIN_VALUE)
    public String chat(@RequestParam(name = "query", defaultValue = "Bonjour") Prompt query,
                       @AuthenticationPrincipal Jwt jwt) {
        String conversationId = jwt != null ? "web-" + jwt.getSubject() : "RestApi";
        return ebankAiAgent.chat(query, conversationId);
    }
}
