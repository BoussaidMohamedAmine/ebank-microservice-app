package ma.ebank.app.reportingservice.kafka;

import ma.ebank.app.reportingservice.entities.AuditEntry;
import ma.ebank.app.reportingservice.repository.AuditEntryRepository;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;

/**
 * Extension « Journal d'audit » : consommateur Kafka INDÉPENDANT (groupe "audit-journal").
 * Il garde sa propre position dans les topics : il peut être arrêté ou relu sans impacter
 * les notifications ni le tableau de bord. Chaque événement n'est journalisé qu'une fois (eventId unique).
 */
@Component
public class AuditJournalListener {

    private static final Logger log = LoggerFactory.getLogger(AuditJournalListener.class);

    private final AuditEntryRepository audit;
    private final JsonMapper json;

    public AuditJournalListener(AuditEntryRepository audit, JsonMapper json) {
        this.audit = audit;
        this.json = json;
    }

    @KafkaListener(topics = {"${app.topics.requested}", "${app.topics.decided}"}, groupId = "audit-journal")
    public void onEvent(ConsumerRecord<String, String> record) {
        JsonNode e = json.readTree(record.value());
        String eventId = e.path("eventId").asString();
        if (audit.existsByEventId(eventId)) {
            log.info("[audit] événement {} déjà journalisé : doublon ignoré", eventId);
            return;
        }
        try {
            audit.save(AuditEntry.builder()
                    .eventId(eventId)
                    .eventType(e.path("eventType").asString())
                    .reference(e.path("reference").asString())
                    .customerId(e.path("customerId").asLong())
                    .customerName(e.path("customerName").asString(null))
                    .channel(e.path("channel").asString(null))
                    .status(e.path("status").asString(null))
                    .amount(e.path("amount").asDouble())
                    .durationMonths(e.path("durationMonths").asInt())
                    .decisionReason(e.path("decisionReason").asString(null))
                    .decidedBy(e.path("decidedBy").asString(null))
                    .occurredAt(Instants.parse(e.path("occurredAt")))
                    .receivedAt(Instant.now())
                    .kafkaPartition(record.partition())
                    .kafkaOffset(record.offset())
                    .build());
            log.info("[audit] {} {} journalisé (partition {}, offset {})",
                    e.path("eventType").asString(), record.key(), record.partition(), record.offset());
        } catch (DataIntegrityViolationException ex) {
            log.info("[audit] événement {} déjà journalisé (contrainte unique)", eventId);
        }
    }
}
