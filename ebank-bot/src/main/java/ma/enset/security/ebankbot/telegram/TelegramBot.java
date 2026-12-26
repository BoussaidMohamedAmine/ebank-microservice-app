package ma.enset.security.ebankbot.telegram;

import jakarta.annotation.PostConstruct;
import ma.enset.security.ebankbot.credit.CreditDraftStore;
import ma.enset.security.ebankbot.credit.CreditDraftStore.Draft;
import ma.enset.security.ebankbot.credit.CreditMcpGateway;
import ma.enset.security.ebankbot.credit.CreditMcpGateway.CreditServiceUnavailableException;
import ma.enset.security.ebankbot.credit.CreditMcpGateway.CreditToolException;
import ma.enset.security.ebankbot.credit.TelegramCreditAgent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.TelegramBotsApi;
import org.telegram.telegrambots.meta.api.methods.ActionType;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.send.SendChatAction;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageReplyMarkup;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.updatesreceivers.DefaultBotSession;
import tools.jackson.databind.JsonNode;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Chatbot Telegram des CLIENTS : dépôt et suivi des demandes de crédit via MCP.
 *
 * Parcours de dépôt sécurisé :
 * 1. Liaison : le client génère un code dans Angular (session Keycloak) et l'envoie ici : /start CODE.
 * 2. Le modèle de langage recueille le montant et la durée, puis prépare un récapitulatif (brouillon en mémoire).
 * 3. Le bot affiche le récapitulatif avec les boutons « Confirmer » / « Annuler ».
 * 4. Seul le clic sur « Confirmer » (ou le mot « confirmer ») déclenche, depuis le CODE du bot, l'appel de l'outil
 *    MCP submitCreditRequest. La référence est renvoyée au client.
 * Un échange interrompu avant confirmation ne crée donc aucune demande.
 *
 * Conversations privées uniquement : dans un groupe, le chatId est partagé par tous les membres et ne
 * permettrait plus de savoir quel client dépose ou consulte une demande.
 */
@Component
@ConditionalOnExpression("!'${telegram.token:}'.isBlank()")
public class TelegramBot extends TelegramLongPollingBot {

    private static final Logger log = LoggerFactory.getLogger(TelegramBot.class);
    private static final Pattern START = Pattern.compile("^/(?:start|lier)(?:@\\w+)?\\s+([A-Za-z0-9]{4,16})\\s*$");
    private static final Pattern CONFIRM = Pattern.compile("^\\s*(confirmer|je confirme|oui,? je confirme)\\s*[.!]?\\s*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern CANCEL = Pattern.compile("^\\s*(/annuler|annuler|non)\\s*[.!]?\\s*$", Pattern.CASE_INSENSITIVE);
    private static final NumberFormat MONEY = NumberFormat.getNumberInstance(Locale.FRANCE);

    @Value("${telegram.token}")
    private String token;
    @Value("${telegram.bot-username:ebank_bot}")
    private String botUsername;

    private final TelegramCreditAgent agent;
    private final CreditMcpGateway credit;
    private final CreditDraftStore drafts;

    public TelegramBot(TelegramCreditAgent agent, CreditMcpGateway credit, CreditDraftStore drafts) {
        this.agent = agent;
        this.credit = credit;
        this.drafts = drafts;
        MONEY.setMaximumFractionDigits(2);
    }

    @PostConstruct
    public void registerTelegramBot() {
        try {
            new TelegramBotsApi(DefaultBotSession.class).registerBot(this);
        } catch (TelegramApiException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public void onUpdateReceived(Update update) {
        try {
            if (update.hasCallbackQuery()) {
                onButton(update.getCallbackQuery());
            } else if (update.hasMessage() && update.getMessage().hasText()) {
                onText(update.getMessage());
            }
        } catch (Exception e) {
            log.error("Erreur de traitement Telegram", e);
        }
    }

    // ------------------------------------------------------------------ Messages texte

    private void onText(Message message) throws TelegramApiException {
        long chatId = message.getChatId();
        String text = message.getText().trim();

        // 0. Groupes et canaux refusés ; on ne répond qu'aux commandes pour ne pas polluer la discussion
        if (!message.getChat().isUserChat()) {
            if (text.startsWith("/")) {
                send(chatId, "🔒 Pour protéger vos données, je ne traite les demandes de crédit qu'en conversation privée.");
            }
            return;
        }

        // 1. Liaison : /start CODE (lien t.me/<bot>?start=CODE) ou /lier CODE
        Matcher start = START.matcher(text);
        if (start.matches()) {
            link(chatId, start.group(1), message.getFrom() == null ? null : message.getFrom().getUserName());
            return;
        }
        if (text.startsWith("/start") || text.startsWith("/aide") || text.startsWith("/help")) {
            send(chatId, welcome());
            return;
        }

        // 2. Conversation liée ?
        Optional<String> customerName;
        try {
            customerName = identity(chatId);
        } catch (CreditServiceUnavailableException e) {
            send(chatId, unavailable(e));
            return;
        }
        if (customerName.isEmpty()) {
            send(chatId, notLinked());
            return;
        }

        // 3. Confirmation / annulation tapée au clavier
        if (CONFIRM.matcher(text).matches() && drafts.current(chatId).isPresent()) {
            confirm(chatId, null);
            return;
        }
        if (CANCEL.matcher(text).matches()) {
            drafts.cancel(chatId);
            send(chatId, "Demande annulée : rien n'a été enregistré.");
            return;
        }

        // 4. Conversation avec l'agent (recueil du montant et de la durée, suivi des demandes)
        execute(SendChatAction.builder().chatId(chatId).action(ActionType.TYPING.toString()).build());
        Draft before = drafts.current(chatId).orElse(null);
        String answer;
        try {
            answer = agent.chat(chatId, text);
        } catch (Exception e) {
            log.error("Erreur de l'agent IA", e);
            answer = "Désolé, l'assistant ne peut pas répondre pour le moment. Réessayez dans un instant.";
        }
        Draft after = drafts.current(chatId).orElse(null);
        if (answer != null && !answer.isBlank()) send(chatId, answer);
        // Un nouveau brouillon a été préparé pendant ce tour : on affiche le récapitulatif à confirmer
        if (after != null && (before == null || !before.id().equals(after.id()))) {
            sendRecap(after);
        }
    }

    // ------------------------------------------------------------------ Boutons

    private void onButton(CallbackQuery query) throws TelegramApiException {
        long chatId = query.getMessage().getChatId();
        String data = query.getData() == null ? "" : query.getData();
        execute(AnswerCallbackQuery.builder().callbackQueryId(query.getId()).build());
        // En conversation privée, Telegram donne le même identifiant à la conversation et à l'utilisateur
        if (chatId != query.getFrom().getId()) return;
        // On retire les boutons du récapitulatif : un seul clic possible
        execute(EditMessageReplyMarkup.builder().chatId(chatId).messageId(query.getMessage().getMessageId())
                .replyMarkup(InlineKeyboardMarkup.builder().keyboard(List.of()).build()).build());
        if (data.startsWith("credit:confirm:")) {
            confirm(chatId, data.substring("credit:confirm:".length()));
        } else if (data.startsWith("credit:cancel:")) {
            drafts.cancel(chatId);
            send(chatId, "Demande annulée : rien n'a été enregistré.");
        }
    }

    // ------------------------------------------------------------------ Actions

    private void link(long chatId, String code, String telegramUsername) throws TelegramApiException {
        try {
            JsonNode res = credit.linkTelegramAccount(code, chatId, telegramUsername);
            send(chatId, "✅ Votre compte Telegram est lié à E-Bank (" + res.path("customerName").asString() + ").\n\n"
                    + "Vous pouvez maintenant :\n• déposer une demande de crédit (ex. « Je voudrais 50 000 MAD sur 3 ans »)\n"
                    + "• consulter vos demandes (ex. « Où en sont mes demandes ? »)");
        } catch (CreditToolException e) {
            send(chatId, "❌ Liaison impossible : " + e.getMessage());
        } catch (CreditServiceUnavailableException e) {
            send(chatId, unavailable(e));
        }
    }

    private void confirm(long chatId, String draftId) throws TelegramApiException {
        Optional<Draft> draft = drafts.take(chatId, draftId);
        if (draft.isEmpty()) {
            send(chatId, "Ce récapitulatif a expiré ou a déjà été traité. Indiquez à nouveau le montant et la durée.");
            return;
        }
        Draft d = draft.get();
        try {
            // Appel de l'outil MCP : la demande est enregistrée et rattachée au client lié à cette conversation
            JsonNode created = credit.submitCreditRequest(chatId, d.amount(), d.durationMonths());
            send(chatId, "✅ Demande enregistrée !\n\nRéférence : " + created.path("reference").asString()
                    + "\nMontant : " + MONEY.format(d.amount()) + " MAD\nDurée : " + d.durationMonths() + " mois"
                    + "\nStatut : En attente\n\nElle apparaît aussi dans votre espace E-Bank. "
                    + "Vous serez notifié de la décision du conseiller.");
        } catch (CreditToolException e) {
            send(chatId, "❌ Demande refusée : " + e.getMessage());
        } catch (CreditServiceUnavailableException e) {
            send(chatId, e.outcomeUnknown() ? uncertain(e)
                    : unavailable(e) + "\n\nVotre demande n'a PAS été enregistrée.");
        }
    }

    private Optional<String> identity(long chatId) {
        JsonNode id = credit.getTelegramIdentity(chatId);
        return id.path("linked").asBoolean() ? Optional.of(id.path("customerName").asString()) : Optional.empty();
    }

    private void sendRecap(Draft d) throws TelegramApiException {
        InlineKeyboardMarkup buttons = InlineKeyboardMarkup.builder().keyboard(List.of(List.of(
                InlineKeyboardButton.builder().text("✅ Confirmer").callbackData("credit:confirm:" + d.id()).build(),
                InlineKeyboardButton.builder().text("✖ Annuler").callbackData("credit:cancel:" + d.id()).build()
        ))).build();
        SendMessage message = new SendMessage(String.valueOf(d.chatId()),
                "📝 Récapitulatif de votre demande de crédit\n\nMontant : " + MONEY.format(d.amount()) + " MAD\nDurée : "
                        + d.durationMonths() + " mois\n\nConfirmez-vous le dépôt de cette demande ?\n"
                        + "(Sans confirmation, rien n'est enregistré. Valable 10 minutes.)");
        message.setReplyMarkup(buttons);
        execute(message);
    }

    // ------------------------------------------------------------------ Textes

    private String welcome() {
        return """
                👋 Bienvenue sur l'assistant crédit E-Bank.

                Pour commencer, liez votre compte :
                1. Connectez-vous à E-Bank (espace client → « Mes crédits »)
                2. Cliquez sur « Lier mon Telegram »
                3. Ouvrez le lien proposé, ou envoyez ici : /start VOTRE_CODE""";
    }

    private String notLinked() {
        return "🔒 Cette conversation n'est pas encore liée à un compte E-Bank.\n\n" + welcome().substring(welcome().indexOf("Pour commencer"));
    }

    private String unavailable(CreditServiceUnavailableException e) {
        return "⚠️ Le service de crédit est momentanément indisponible. Réessayez dans quelques minutes.\n"
                + "Numéro d'incident : " + e.traceId();
    }

    /** La réponse n'est pas arrivée : la demande a pu être créée, on évite un second dépôt à l'aveugle. */
    private String uncertain(CreditServiceUnavailableException e) {
        return "⚠️ Le service de crédit n'a pas répondu à temps : je ne sais pas si votre demande a été enregistrée.\n"
                + "Avant de recommencer, vérifiez dans « Mes crédits » ou demandez-moi « Où en sont mes demandes ? ».\n"
                + "Numéro d'incident : " + e.traceId();
    }

    private void send(long chatId, String text) throws TelegramApiException {
        execute(new SendMessage(String.valueOf(chatId), text));
    }

    @Override
    public String getBotUsername() {
        // Exigé non vide par la bibliothèque ; Docker transmet une chaîne vide si la variable n'est pas renseignée
        return botUsername == null || botUsername.isBlank() ? "ebank_bot" : botUsername;
    }

    @Override
    public String getBotToken() {
        return token;
    }
}
