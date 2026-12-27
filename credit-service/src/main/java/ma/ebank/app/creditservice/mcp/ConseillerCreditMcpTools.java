package ma.ebank.app.creditservice.mcp;

import ma.ebank.app.creditservice.dto.CreditDtos.CreditRequestDto;
import ma.ebank.app.creditservice.entities.Channel;
import ma.ebank.app.creditservice.entities.CreditStatus;
import ma.ebank.app.creditservice.security.CurrentUser;
import ma.ebank.app.creditservice.service.CreditService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.text.Normalizer;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Outils MCP de CONSULTATION de toutes les demandes de crédit, choisis par l'agent IA de l'assistant web.
 *
 * Sécurité : l'assistant appelle /mcp avec le token du CONSEILLER connecté, et chaque outil vérifie ce rôle.
 * Le compte de service du chatbot (rôle BOT, conversations Telegram des clients) est refusé.
 * Aucun outil n'accepte ou ne refuse une demande : la décision se prend dans l'écran « Demandes de crédit ».
 */
@Component
public class ConseillerCreditMcpTools {

    private static final Logger log = LoggerFactory.getLogger(ConseillerCreditMcpTools.class);

    private final CreditService credits;

    public ConseillerCreditMcpTools(CreditService credits) {
        this.credits = credits;
    }

    @McpTool(description = """
            Liste les demandes de crédit des clients : toutes, ou filtrées par statut, canal ou nom de client.
            À appeler à chaque question sur les demandes de crédit, car elles changent souvent.
            Ne remplir un filtre que si l'utilisateur l'a demandé.""")
    public String searchCreditRequests(
            @McpToolParam(required = false, description = "statut demandé : PENDING (en attente, pas encore traitée), ACCEPTED (acceptée) ou REJECTED (refusée). Ne pas remplir pour toutes les demandes") String status,
            @McpToolParam(required = false, description = "canal de dépôt demandé : WEB ou TELEGRAM. Ne pas remplir pour tous les canaux") String channel,
            @McpToolParam(required = false, description = "nom du client demandé, ou une partie de son nom. Ne pas remplir pour tous les clients") String customerName) {
        CurrentUser.requireRole("CONSEILLER");
        log.info("Outil MCP searchCreditRequests appelé pour {} : statut={}, canal={}, client={}",
                CurrentUser.username(), status, channel, customerName);
        Set<CreditStatus> statuses = statuses(status);
        if (statuses.isEmpty()) {
            return "Je n'ai pas compris le statut demandé. Vous pouvez demander toutes les demandes de crédit, "
                    + "ou seulement celles en attente, acceptées ou refusées.";
        }
        Channel channelFilter = channel(channel);
        String name = isBlank(customerName) ? null : customerName.trim();
        List<CreditRequestDto> found = credits.search(null, channelFilter, null, null).stream()
                .filter(c -> statuses.contains(c.status()))
                .filter(c -> name == null || matches(c.customerName(), name))
                .toList();
        return CreditRequestText.list(found, statuses, channelFilter, name);
    }

    @McpTool(description = "Donne le détail d'une demande de crédit à partir de sa référence (ex. CR-2026-000012)")
    public String getCreditRequest(
            @McpToolParam(description = "référence de la demande, ex. CR-2026-000012") String reference) {
        CurrentUser.requireRole("CONSEILLER");
        log.info("Outil MCP getCreditRequest appelé pour {} : {}", CurrentUser.username(), reference);
        try {
            return CreditRequestText.one(CreditRequestDto.of(credits.find(reference.trim().toUpperCase(Locale.ROOT))));
        } catch (ResponseStatusException e) {
            return "Aucune demande de crédit ne porte la référence " + reference.trim() + ".";
        }
    }

    /** Le modèle envoie le code (REJECTED), le mot français (« refusées ») ou plusieurs statuts : tout est accepté. */
    static Set<CreditStatus> statuses(String value) {
        if (isBlank(value)) return EnumSet.allOf(CreditStatus.class);
        String text = normalize(value);
        Set<CreditStatus> statuses = EnumSet.noneOf(CreditStatus.class);
        if (text.matches(".*(pend|attent|cours).*")) statuses.add(CreditStatus.PENDING);
        if (text.matches(".*(accep|approuv|valid).*")) statuses.add(CreditStatus.ACCEPTED);
        if (text.matches(".*(reject|rejet|refus).*")) statuses.add(CreditStatus.REJECTED);
        return statuses.isEmpty() && text.matches("(all|any|tou(t|s|te|tes))") ? EnumSet.allOf(CreditStatus.class) : statuses;
    }

    private static Channel channel(String value) {
        if (isBlank(value)) return null;
        String text = normalize(value);
        boolean web = text.contains("web");
        boolean telegram = text.contains("telegram");
        return web == telegram ? null : web ? Channel.WEB : Channel.TELEGRAM;
    }

    /** Tous les mots cherchés doivent être dans le nom, sans tenir compte de l'ordre, des accents ni des majuscules. */
    private static boolean matches(String name, String search) {
        String normalized = name == null ? "" : normalize(name);
        for (String word : normalize(search).split("\\s+")) {
            if (!normalized.contains(word)) return false;
        }
        return true;
    }

    /** Le modèle envoie parfois "null" ou une chaîne vide pour un filtre absent. */
    private static boolean isBlank(String value) {
        return value == null || value.isBlank() || "null".equalsIgnoreCase(value.trim());
    }

    private static String normalize(String value) {
        return Normalizer.normalize(value.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}
