package ma.enset.security.ebankbot.credit;

import ma.enset.security.ebankbot.credit.CreditMcpGateway.CreditServiceUnavailableException;
import ma.enset.security.ebankbot.credit.CreditMcpGateway.CreditToolException;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * Outils proposés au modèle de langage dans la conversation Telegram d'un CLIENT.
 *
 * Le chatId ne fait PAS partie des paramètres visibles par le modèle : il est injecté par le code du bot
 * (ToolContext). Le modèle ne peut donc ni choisir ni usurper l'identité du client.
 * Ces outils ne créent jamais de demande : prepareCreditRequest prépare un récapitulatif, et seul le clic
 * sur « Confirmer » (traité par le code, pas par l'IA) déclenche l'appel MCP d'enregistrement.
 */
@Component
public class TelegramCreditTools {

    public static final String CHAT_ID = "chatId";

    private final CreditDraftStore drafts;
    private final CreditMcpGateway credit;

    public TelegramCreditTools(CreditDraftStore drafts, CreditMcpGateway credit) {
        this.drafts = drafts;
        this.credit = credit;
    }

    @Tool(description = """
            Prépare le récapitulatif d'une demande de crédit quand le client a donné le montant ET la durée.
            N'enregistre PAS la demande : le client devra confirmer avec le bouton « Confirmer ».
            Convertir la durée en mois (ex. 2 ans = 24 mois).""")
    public String prepareCreditRequest(
            @ToolParam(description = "montant demandé en dirhams (MAD), entre 1000 et 2000000") double amount,
            @ToolParam(description = "durée du crédit en MOIS, entre 6 et 360") int durationMonths,
            ToolContext context) {
        if (amount < 1000 || amount > 2_000_000) {
            return "Montant refusé : il doit être compris entre 1 000 et 2 000 000 MAD. Demande au client un autre montant.";
        }
        if (durationMonths < 6 || durationMonths > 360) {
            return "Durée refusée : elle doit être comprise entre 6 et 360 mois. Demande au client une autre durée.";
        }
        drafts.put(chatId(context), amount, durationMonths);
        return "Récapitulatif préparé et affiché au client avec les boutons Confirmer / Annuler. "
                + "La demande N'EST PAS encore enregistrée : invite le client à vérifier puis à cliquer sur « Confirmer ».";
    }

    @Tool(description = "Liste les demandes de crédit du client (référence, montant, durée, statut, motif de décision).")
    public String listMyCreditRequests(ToolContext context) {
        try {
            JsonNode list = credit.listMyCreditRequests(chatId(context));
            if (!list.isArray() || list.isEmpty()) return "Le client n'a encore aucune demande de crédit.";
            StringBuilder sb = new StringBuilder();
            for (JsonNode c : list) {
                sb.append("- ").append(c.path("reference").asString())
                        .append(" : ").append(c.path("amount").asDouble()).append(" MAD sur ")
                        .append(c.path("durationMonths").asInt()).append(" mois, déposée via ")
                        .append(c.path("channel").asString()).append(", statut ")
                        .append(label(c.path("status").asString()));
                String reason = c.path("decisionReason").asString("");
                if (!reason.isBlank()) sb.append(" (motif : ").append(reason).append(")");
                sb.append('\n');
            }
            return sb.toString();
        } catch (CreditServiceUnavailableException e) {
            return "Le service de crédit est momentanément indisponible (incident " + e.traceId() + "). Dis-le au client.";
        } catch (CreditToolException e) {
            return "Erreur : " + e.getMessage();
        }
    }

    static String label(String status) {
        return switch (status) {
            case "PENDING" -> "En attente";
            case "ACCEPTED" -> "Acceptée";
            case "REJECTED" -> "Refusée";
            default -> status;
        };
    }

    private static long chatId(ToolContext context) {
        Object id = context.getContext().get(CHAT_ID);
        if (id instanceof Number n) return n.longValue();
        throw new IllegalStateException("chatId absent du contexte");
    }
}
