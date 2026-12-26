package ma.ebank.app.creditservice.entities;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * Pattern "transactional outbox" : l'événement est écrit dans la MÊME transaction que la demande,
 * puis un relais le publie dans Kafka. Ainsi l'événement est publié après l'enregistrement en base,
 * et n'est jamais perdu si Kafka est momentanément indisponible.
 * L'eventId (UUID) est l'identifiant unique de l'événement, utilisé par les consommateurs pour l'idempotence.
 */
@Entity
@Table(name = "outbox_event", indexes = {
        @Index(columnList = "publishedAt"),
        @Index(columnList = "aggregateReference")})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class OutboxEvent {
    @Id
    @Column(length = 36)
    private String eventId;

    /** CREDIT_REQUESTED ou CREDIT_DECIDED */
    @Column(nullable = false, length = 32)
    private String eventType;

    @Column(nullable = false, length = 64)
    private String topic;

    /** Référence de la demande = clé du message Kafka (même partition, donc ordre garanti par demande). */
    @Column(nullable = false, length = 32)
    private String aggregateReference;

    /** Événement sérialisé en JSON (corps du message Kafka). */
    @Column(nullable = false, length = 8000)
    private String payload;

    @Column(nullable = false)
    private Instant createdAt;
    private Instant publishedAt;

    private int replayCount;
    private Instant lastReplayedAt;
}
