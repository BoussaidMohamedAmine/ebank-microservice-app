package ma.ebank.app.reportingservice.entities;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/** Événements déjà appliqués à la vue de lecture : un rejeu ne compte jamais deux fois. */
@Entity
@Table(name = "dashboard_processed_event")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ProcessedEvent {
    @Id
    @Column(length = 36)
    private String eventId;
    private Instant processedAt;
}
