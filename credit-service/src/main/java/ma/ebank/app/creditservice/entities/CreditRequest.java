package ma.ebank.app.creditservice.entities;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * Une demande de crédit. Elle naît "En attente" (PENDING) quel que soit le canal de dépôt,
 * puis passe une seule fois à ACCEPTED ou REJECTED avec le motif du conseiller.
 */
@Entity
@Table(name = "credit_request", indexes = {
        @Index(columnList = "customerId"),
        @Index(columnList = "status"),
        @Index(columnList = "createdAt")})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class CreditRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Référence lisible remise au client, ex. CR-2026-000012 (clé des messages Kafka). */
    @Column(unique = true, length = 32)
    private String reference;

    /** Identité vérifiée du client : customerId du token Keycloak ou de la liaison Telegram. */
    @Column(nullable = false)
    private Long customerId;
    private String customerUsername;
    private String customerName;

    @Column(nullable = false)
    private Double amount;
    @Column(nullable = false)
    private Integer durationMonths;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Channel channel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private CreditStatus status;

    @Column(length = 500)
    private String decisionReason;
    private String decidedBy;

    @Column(nullable = false)
    private Instant createdAt;
    private Instant decidedAt;

    /** Verrou optimiste : deux conseillers ne peuvent pas décider en même temps. */
    @Version
    private Long version;
}
