package ma.ebank.app.notificationservice.entities;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * Notification consultable par le client dans Angular.
 * eventId est UNIQUE : c'est la garantie d'idempotence. Si Kafka livre deux fois le même événement
 * (rejeu, redémarrage avant validation de l'offset), la base refuse la seconde notification.
 */
@Entity
@Table(name = "notification", indexes = @Index(columnList = "customerId"),
        uniqueConstraints = @UniqueConstraint(name = "uk_notification_event", columnNames = "eventId"))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Notification {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 36)
    private String eventId;

    @Column(nullable = false)
    private Long customerId;

    @Column(nullable = false, length = 32)
    private String reference;

    /** ACCEPTED ou REJECTED */
    @Column(nullable = false, length = 16)
    private String status;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, length = 1000)
    private String message;

    @Column(name = "is_read", nullable = false)
    private boolean read;

    @Column(nullable = false)
    private Instant createdAt;
}
