package ma.ebank.app.reportingservice.entities;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * Extension « Tableau de bord alimenté par Kafka » : vue de lecture (read model) d'une demande,
 * construite UNIQUEMENT à partir des événements, sans jamais interroger credit-service.
 */
@Entity
@Table(name = "credit_view", indexes = @Index(columnList = "createdAt"))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class CreditView {
    @Id
    @Column(length = 32)
    private String reference;
    private Long customerId;
    private String channel;
    private String status;
    private Double amount;
    private Integer durationMonths;
    private Instant createdAt;
    private Instant decidedAt;
    private Instant lastEventAt;
}
