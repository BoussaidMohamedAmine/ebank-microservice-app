package ma.ebank.app.creditservice.events;

import java.time.Instant;

/**
 * Événement publié dans Kafka (valeur JSON, clé = référence de la demande).
 *
 * @param eventId    identifiant unique de l'événement : les consommateurs l'utilisent pour ignorer les doublons
 * @param eventType  CREDIT_REQUESTED (dépôt) ou CREDIT_DECIDED (décision du conseiller)
 */
public record CreditEvent(
        String eventId,
        String eventType,
        Instant occurredAt,
        String reference,
        Long customerId,
        String customerName,
        Double amount,
        Integer durationMonths,
        String channel,
        String status,
        String decisionReason,
        String decidedBy,
        Instant createdAt,
        Instant decidedAt) {

    public static final String REQUESTED = "CREDIT_REQUESTED";
    public static final String DECIDED = "CREDIT_DECIDED";
}
