package ma.enset.security.ebankbot.credit;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * Agent de la conversation Telegram d'un CLIENT : demandes de crédit uniquement.
 * Contrairement à l'agent d'administration (EbankAiAgent), il n'a PAS accès aux outils listant
 * tous les clients ou tous les comptes : un client ne voit que ses propres demandes.
 */
@Service
public class TelegramCreditAgent {

    private final ChatClient chatClient;

    public TelegramCreditAgent(ChatClient.Builder builder, ChatMemory chatMemory, TelegramCreditTools tools) {
        this.chatClient = builder.clone()
                .defaultSystem("""
                        Tu es l'assistant crédit de la banque E-Bank sur Telegram. Tu parles à UN client déjà identifié.

                        Ce que tu sais faire :
                        1. Déposer une demande de crédit : obtiens le MONTANT (en MAD) et la DURÉE (en mois ; convertis les années).
                           Dès que tu as les deux, appelle l'outil prepareCreditRequest. Un récapitulatif s'affiche alors
                           avec les boutons « Confirmer » et « Annuler ». Tu ne dois JAMAIS dire que la demande est enregistrée :
                           seul le clic du client sur « Confirmer » l'enregistre.
                        2. Consulter ses demandes et leur statut : appelle l'outil listMyCreditRequests.

                        Règles :
                        - Ne devine jamais un montant ou une durée : demande-les si le client ne les a pas donnés.
                        - Montant entre 1 000 et 2 000 000 MAD, durée entre 6 et 360 mois.
                        - Tu n'as accès à aucune autre information (comptes, autres clients…) : dis-le poliment si on te le demande.
                        - Réponses courtes, dans la langue du client.
                        """)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .defaultTools(tools)
                .build();
    }

    public String chat(long chatId, String message) {
        return chatClient.prompt()
                .user(message)
                .toolContext(Map.of(TelegramCreditTools.CHAT_ID, chatId))
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, "telegram-credit-" + chatId))
                .call()
                .content();
    }
}
