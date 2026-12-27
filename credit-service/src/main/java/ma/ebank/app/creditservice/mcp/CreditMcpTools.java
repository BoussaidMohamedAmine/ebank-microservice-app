package ma.ebank.app.creditservice.mcp;

import ma.ebank.app.creditservice.dto.CreditDtos.CreditRequestDto;
import ma.ebank.app.creditservice.entities.Channel;
import ma.ebank.app.creditservice.entities.TelegramLink;
import ma.ebank.app.creditservice.security.CurrentUser;
import ma.ebank.app.creditservice.service.CreditService;
import ma.ebank.app.creditservice.service.CreditService.Applicant;
import ma.ebank.app.creditservice.service.TelegramLinkService;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

/**
 * Outils MCP des conversations Telegram, exposés sur /mcp et réservés au compte de service du chatbot (rôle BOT).
 * Les outils de l'assistant du conseiller sont dans ConseillerCreditMcpTools.
 *
 * Sécurité de l'identité : le chatbot ne transmet JAMAIS un identifiant de client. Il transmet le chatId
 * de la conversation Telegram, et c'est ce service qui retrouve le client grâce à la liaison faite
 * depuis une session Angular authentifiée. Une conversation non liée ne peut rien déposer.
 */
@Component
public class CreditMcpTools {

    private final CreditService credits;
    private final TelegramLinkService links;

    public CreditMcpTools(CreditService credits, TelegramLinkService links) {
        this.credits = credits;
        this.links = links;
    }

    @McpTool(description = "Lie une conversation Telegram à un client E-Bank grâce au code à usage unique généré dans l'application web")
    public Map<String, Object> linkTelegramAccount(
            @McpToolParam(description = "code de liaison affiché dans E-Bank") String code,
            @McpToolParam(description = "identifiant de la conversation Telegram") Long chatId,
            @McpToolParam(description = "nom d'utilisateur Telegram (facultatif)", required = false) String telegramUsername) {
        CurrentUser.requireRole("BOT");
        TelegramLink link = links.link(code, chatId, telegramUsername);
        return Map.of("linked", true, "customerName", link.getCustomerName());
    }

    @McpTool(description = "Indique si une conversation Telegram est liée à un client E-Bank, et lequel")
    public Map<String, Object> getTelegramIdentity(
            @McpToolParam(description = "identifiant de la conversation Telegram") Long chatId) {
        CurrentUser.requireRole("BOT");
        return links.applicantOf(chatId)
                .<Map<String, Object>>map(a -> Map.of("linked", true, "customerName", a.name()))
                .orElse(Map.of("linked", false));
    }

    @McpTool(description = "Enregistre une demande de crédit CONFIRMÉE par le client Telegram. Renvoie la référence de la demande.")
    public CreditRequestDto submitCreditRequest(
            @McpToolParam(description = "identifiant de la conversation Telegram liée") Long chatId,
            @McpToolParam(description = "montant demandé en MAD") Double amount,
            @McpToolParam(description = "durée du crédit en mois") Integer durationMonths) {
        return credits.submit(applicant(chatId), amount, durationMonths, Channel.TELEGRAM);
    }

    @McpTool(description = "Liste les demandes de crédit du client lié à cette conversation Telegram (statut, motif de décision)")
    public List<CreditRequestDto> listMyCreditRequests(
            @McpToolParam(description = "identifiant de la conversation Telegram liée") Long chatId) {
        return credits.ofCustomer(applicant(chatId).customerId());
    }

    private Applicant applicant(Long chatId) {
        CurrentUser.requireRole("BOT");
        return links.applicantOf(chatId).orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Cette conversation Telegram n'est liée à aucun client E-Bank"));
    }
}
