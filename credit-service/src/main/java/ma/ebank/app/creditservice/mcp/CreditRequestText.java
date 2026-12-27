package ma.ebank.app.creditservice.mcp;

import ma.ebank.app.creditservice.dto.CreditDtos.CreditRequestDto;
import ma.ebank.app.creditservice.entities.Channel;
import ma.ebank.app.creditservice.entities.CreditStatus;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Texte (Markdown) renvoyé par les outils MCP du conseiller, avec les totaux.
 * L'assistant l'affiche tel quel : aucune demande ne peut être oubliée, aucun nom ni montant déformé.
 */
final class CreditRequestText {

    /** Au-delà, la liste est coupée et le conseiller en est prévenu. */
    static final int MAX_ROWS = 50;

    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.of("Africa/Casablanca"));

    private CreditRequestText() {
    }

    static String list(List<CreditRequestDto> found, Set<CreditStatus> statuses, Channel channel, String customerName) {
        // Les filtres appliqués sont toujours écrits dans le titre : le conseiller voit ce que l'agent a compris
        StringBuilder sb = new StringBuilder("**Demandes de crédit");
        if (!statuses.equals(EnumSet.allOf(CreditStatus.class))) {
            sb.append(' ').append(statuses.stream().map(s -> plural(s).toLowerCase(Locale.ROOT)).collect(Collectors.joining(" ou ")));
        }
        if (channel != null) sb.append(" via ").append(label(channel));
        if (customerName != null) sb.append(" pour « ").append(customerName.replace("*", "")).append(" »");
        sb.append(" : ").append(found.size()).append("**\n");

        if (found.isEmpty()) return sb.append("\nAucune demande ne correspond.").toString();
        if (statuses.size() > 1) {
            sb.append(statuses.stream()
                    .map(s -> plural(s) + " : " + found.stream().filter(c -> c.status() == s).count())
                    .collect(Collectors.joining(" · "))).append('\n');
        }
        for (int i = 0; i < Math.min(found.size(), MAX_ROWS); i++) {
            CreditRequestDto c = found.get(i);
            sb.append('\n').append(i + 1).append(". **").append(c.reference()).append("** · ").append(customer(c)).append('\n')
                    .append(details(c));
        }
        if (found.size() > MAX_ROWS) {
            sb.append("\nSeules les ").append(MAX_ROWS).append(" plus récentes sont affichées. ")
                    .append("Précisez un statut, un canal ou un client pour réduire la liste.");
        }
        return sb.toString();
    }

    static String one(CreditRequestDto c) {
        return "**Demande " + c.reference() + "** · " + customer(c) + "\n" + details(c);
    }

    private static String customer(CreditRequestDto c) {
        return (c.customerName() == null ? "client inconnu" : c.customerName()) + " (client n° " + c.customerId() + ")";
    }

    private static String details(CreditRequestDto c) {
        StringBuilder sb = new StringBuilder()
                .append("  - Montant : ").append(String.format(Locale.FRANCE, "%,.2f", c.amount()).replaceAll("[\\u00A0\\u202F]", " "))
                .append(" MAD sur ").append(c.durationMonths()).append(" mois\n")
                .append("  - Statut : ").append(singular(c.status())).append('\n')
                .append("  - Déposée le ").append(date(c.createdAt())).append(" via ").append(label(c.channel())).append('\n');
        if (c.decidedBy() != null) {
            sb.append("  - Décision prise par ").append(c.decidedBy()).append(" le ").append(date(c.decidedAt())).append('\n');
        }
        if (c.decisionReason() != null && !c.decisionReason().isBlank()) {
            sb.append("  - Motif : ").append(c.decisionReason().replaceAll("\\s+", " ")).append('\n');
        }
        return sb.toString();
    }

    private static String plural(CreditStatus status) {
        return switch (status) {
            case PENDING -> "En attente";
            case ACCEPTED -> "Acceptées";
            case REJECTED -> "Refusées";
        };
    }

    private static String singular(CreditStatus status) {
        return switch (status) {
            case PENDING -> "En attente";
            case ACCEPTED -> "Acceptée";
            case REJECTED -> "Refusée";
        };
    }

    private static String label(Channel channel) {
        return channel == Channel.WEB ? "le web" : "Telegram";
    }

    private static String date(Instant instant) {
        return instant == null ? "date inconnue" : DATE.format(instant);
    }
}
