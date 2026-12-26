package ma.ebank.app.creditservice.dto;

import jakarta.validation.constraints.*;
import ma.ebank.app.creditservice.entities.Channel;
import ma.ebank.app.creditservice.entities.CreditRequest;
import ma.ebank.app.creditservice.entities.CreditStatus;

import java.time.Instant;

/** Objets échangés avec Angular et avec le chatbot (outils MCP). */
public final class CreditDtos {

    private CreditDtos() {
    }

    /** Dépôt depuis Angular : montant (MAD) et durée (mois). Les mêmes règles s'appliquent au canal Telegram. */
    public record NewCreditRequest(
            @NotNull(message = "Le montant est obligatoire")
            @DecimalMin(value = "1000", message = "Le montant minimum est de 1 000 MAD")
            @DecimalMax(value = "2000000", message = "Le montant maximum est de 2 000 000 MAD")
            Double amount,
            @NotNull(message = "La durée est obligatoire")
            @Min(value = 6, message = "La durée minimum est de 6 mois")
            @Max(value = 360, message = "La durée maximum est de 360 mois (30 ans)")
            Integer durationMonths) {
    }

    /** Décision du conseiller : ACCEPTED ou REJECTED, toujours avec un motif. */
    public record DecisionRequest(
            @NotNull(message = "La décision est obligatoire (ACCEPTED ou REJECTED)")
            CreditStatus decision,
            @NotBlank(message = "Le motif est obligatoire")
            @Size(min = 3, max = 500, message = "Le motif doit faire entre 3 et 500 caractères")
            String reason) {
    }

    public record CreditRequestDto(
            String reference,
            Long customerId,
            String customerName,
            Double amount,
            Integer durationMonths,
            Channel channel,
            CreditStatus status,
            String decisionReason,
            String decidedBy,
            Instant createdAt,
            Instant decidedAt) {

        public static CreditRequestDto of(CreditRequest c) {
            return new CreditRequestDto(c.getReference(), c.getCustomerId(), c.getCustomerName(), c.getAmount(),
                    c.getDurationMonths(), c.getChannel(), c.getStatus(), c.getDecisionReason(), c.getDecidedBy(),
                    c.getCreatedAt(), c.getDecidedAt());
        }
    }

    /** Indicateurs du tableau de bord conseiller (sur la période de dépôt filtrée). */
    public record CreditStats(
            long pending,
            long accepted,
            long rejected,
            long total,
            long web,
            long telegram,
            /** Délai moyen dépôt → décision des demandes traitées, en secondes (null si aucune). */
            Long averageDecisionSeconds) {
    }

    public record OutboxEventDto(String eventId, String eventType, String topic, String reference,
                                 Instant createdAt, Instant publishedAt, int replayCount, Instant lastReplayedAt) {
    }

    public record LinkCodeDto(String code, Instant expiresAt, String botUsername, String deepLink) {
    }

    public record LinkStatusDto(boolean linked, String telegramUsername, Instant linkedAt) {
    }

    public record ApiError(int status, String message) {
    }
}
