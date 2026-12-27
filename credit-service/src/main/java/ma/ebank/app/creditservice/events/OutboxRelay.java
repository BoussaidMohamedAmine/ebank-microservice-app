package ma.ebank.app.creditservice.events;

import ma.ebank.app.creditservice.entities.OutboxEvent;
import ma.ebank.app.creditservice.repository.OutboxEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Relais de l'outbox vers Kafka : chaque seconde, publie les événements enregistrés et pas encore envoyés.
 * Clé du message = référence de la demande. Si Kafka est indisponible, l'événement reste dans l'outbox
 * et sera publié au prochain passage (aucune perte).
 */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxEventRepository outbox;
    private final KafkaTemplate<String, String> kafka;

    public OutboxRelay(OutboxEventRepository outbox, KafkaTemplate<String, String> kafka) {
        this.outbox = outbox;
        this.kafka = kafka;
    }

    @Scheduled(fixedDelayString = "${app.outbox.delay-ms:1000}")
    @Transactional
    public void publishPending() {
        List<OutboxEvent> pending = outbox.findByPublishedAtIsNullOrderByCreatedAtAsc(Limit.of(50));
        for (OutboxEvent event : pending) {
            try {
                send(event);
                event.setPublishedAt(Instant.now());
                log.info("Événement {} publié sur {} (clé {})", event.getEventType(), event.getTopic(), event.getAggregateReference());
            } catch (Exception e) {
                log.warn("Kafka indisponible, l'événement {} sera republié plus tard : {}", event.getEventId(), e.getMessage());
                return; // on garde l'ordre : on réessaiera au prochain passage
            }
        }
    }

    /**
     * Démonstration : republie un événement DÉJÀ publié, avec le même eventId et la même clé.
     * Les consommateurs doivent l'ignorer (idempotence) : aucune notification ni ligne d'audit en double.
     */
    @Transactional
    public OutboxEvent replay(String eventId) {
        OutboxEvent event = outbox.findById(eventId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Événement introuvable : " + eventId));
        try {
            send(event);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Messagerie indisponible : " + e.getMessage());
        }
        event.setReplayCount(event.getReplayCount() + 1);
        event.setLastReplayedAt(Instant.now());
        log.info("Événement {} REJOUÉ ({} fois)", event.getEventId(), event.getReplayCount());
        return event;
    }

    private void send(OutboxEvent event) throws Exception {
        kafka.send(event.getTopic(), event.getAggregateReference(), event.getPayload()).get(5, TimeUnit.SECONDS);
    }
}
