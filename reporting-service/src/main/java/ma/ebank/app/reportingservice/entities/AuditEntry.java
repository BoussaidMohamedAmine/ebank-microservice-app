package ma.ebank.app.reportingservice.entities;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/** Extension « Journal d'audit » : une ligne par événement de dépôt ou de décision (eventId unique). */
@Entity
@Table(name = "audit_entry", indexes = @Index(columnList = "reference"),
        uniqueConstraints = @UniqueConstraint(name = "uk_audit_event", columnNames = "eventId"))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AuditEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 36)
    private String eventId;
    @Column(nullable = false, length = 32)
    private String eventType;
    @Column(nullable = false, length = 32)
    private String reference;

    private Long customerId;
    private String customerName;
    private String channel;
    private String status;
    private Double amount;
    private Integer durationMonths;
    @Column(length = 500)
    private String decisionReason;
    private String decidedBy;

    /** Moment de l'action métier (dépôt ou décision) */
    private Instant occurredAt;
    /** Moment où le journal a reçu l'événement */
    private Instant receivedAt;
    /** Partition et offset Kafka : traçabilité de la lecture */
    private Integer kafkaPartition;
    private Long kafkaOffset;
}
