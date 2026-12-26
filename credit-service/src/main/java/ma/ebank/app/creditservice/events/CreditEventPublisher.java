package ma.ebank.app.creditservice.events;

import ma.ebank.app.creditservice.entities.CreditRequest;
import ma.ebank.app.creditservice.entities.OutboxEvent;
import ma.ebank.app.creditservice.repository.OutboxEventRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.UUID;

/**
 * Enregistre l'événement dans l'outbox, dans la transaction de la demande.
 * Rien n'est envoyé à Kafka ici : c'est OutboxRelay qui publie, une fois la transaction validée.
 */
@Component
public class CreditEventPublisher {

    private final OutboxEventRepository outbox;
    private final JsonMapper json;
    private final String requestedTopic;
    private final String decidedTopic;

    public CreditEventPublisher(OutboxEventRepository outbox, JsonMapper json,
                                @Value("${app.topics.requested}") String requestedTopic,
                                @Value("${app.topics.decided}") String decidedTopic) {
        this.outbox = outbox;
        this.json = json;
        this.requestedTopic = requestedTopic;
        this.decidedTopic = decidedTopic;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void requested(CreditRequest c) {
        save(CreditEvent.REQUESTED, requestedTopic, c);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void decided(CreditRequest c) {
        save(CreditEvent.DECIDED, decidedTopic, c);
    }

    private void save(String type, String topic, CreditRequest c) {
        Instant now = Instant.now();
        CreditEvent event = new CreditEvent(UUID.randomUUID().toString(), type, now, c.getReference(),
                c.getCustomerId(), c.getCustomerName(), c.getAmount(), c.getDurationMonths(), c.getChannel().name(),
                c.getStatus().name(), c.getDecisionReason(), c.getDecidedBy(), c.getCreatedAt(), c.getDecidedAt());
        outbox.save(OutboxEvent.builder()
                .eventId(event.eventId())
                .eventType(type)
                .topic(topic)
                .aggregateReference(c.getReference())
                .payload(json.writeValueAsString(event))
                .createdAt(now)
                .build());
    }
}
