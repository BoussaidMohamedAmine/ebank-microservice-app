package ma.ebank.app.notificationservice.kafka;

import ma.ebank.app.notificationservice.entities.Notification;
import ma.ebank.app.notificationservice.repository.NotificationRepository;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.text.NumberFormat;
import java.time.Instant;
import java.util.Locale;

/**
 * Consomme les événements de DÉCISION (topic credit.decided) et crée une notification pour le client.
 *
 * - Groupe de consommateurs "notification-service" : si le service est arrêté pendant une décision,
 *   l'offset n'avance pas ; au redémarrage il lit les événements en attente → le client reçoit sa notification.
 * - Idempotence : un événement déjà traité (même eventId) est ignoré, et la contrainte unique en base
 *   empêche tout doublon même en cas de livraisons concurrentes.
 */
@Component
public class CreditDecisionListener {

    private static final Logger log = LoggerFactory.getLogger(CreditDecisionListener.class);

    private final NotificationRepository notifications;
    private final JsonMapper json;

    public CreditDecisionListener(NotificationRepository notifications, JsonMapper json) {
        this.notifications = notifications;
        this.json = json;
    }

    @KafkaListener(topics = "${app.topics.decided}", groupId = "${spring.kafka.consumer.group-id}")
    public void onDecision(ConsumerRecord<String, String> record) {
        JsonNode event = json.readTree(record.value());
        String eventId = event.path("eventId").asString();
        if (!"CREDIT_DECIDED".equals(event.path("eventType").asString())) {
            return;
        }
        if (notifications.existsByEventId(eventId)) {
            log.info("Événement {} déjà traité (clé {}) : doublon ignoré, aucune notification créée", eventId, record.key());
            return;
        }
        String reference = event.path("reference").asString();
        boolean accepted = "ACCEPTED".equals(event.path("status").asString());
        String amount = NumberFormat.getNumberInstance(Locale.FRANCE).format(event.path("amount").asDouble());
        String reason = event.path("decisionReason").asString("");
        Notification notification = Notification.builder()
                .eventId(eventId)
                .customerId(event.path("customerId").asLong())
                .reference(reference)
                .status(event.path("status").asString())
                .title(accepted ? "Demande " + reference + " acceptée" : "Demande " + reference + " refusée")
                .message("Votre demande de crédit de " + amount + " MAD sur " + event.path("durationMonths").asInt()
                        + " mois a été " + (accepted ? "acceptée" : "refusée") + "."
                        + (reason.isBlank() ? "" : " Motif : " + reason))
                .read(false)
                .createdAt(Instant.now())
                .build();
        try {
            notifications.save(notification);
            log.info("Notification créée pour le client {} (demande {}, événement {})",
                    notification.getCustomerId(), reference, eventId);
        } catch (DataIntegrityViolationException e) {
            log.info("Événement {} déjà traité (contrainte unique) : doublon ignoré", eventId);
        }
    }
}
