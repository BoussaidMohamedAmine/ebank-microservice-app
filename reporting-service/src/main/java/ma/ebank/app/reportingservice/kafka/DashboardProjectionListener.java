package ma.ebank.app.reportingservice.kafka;

import ma.ebank.app.reportingservice.entities.CreditView;
import ma.ebank.app.reportingservice.entities.ProcessedEvent;
import ma.ebank.app.reportingservice.repository.CreditViewRepository;
import ma.ebank.app.reportingservice.repository.ProcessedEventRepository;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;

/**
 * Extension « Tableau de bord alimenté par Kafka » : projection des événements dans une vue de lecture
 * (groupe "dashboard-view", indépendant).
 *
 * Idempotence : l'eventId est mémorisé DANS LA MÊME TRANSACTION que la mise à jour de la vue.
 * Un événement rejoué, ou relu après un redémarrage avant validation de l'offset, est détecté et ignoré :
 * les compteurs ne bougent pas.
 */
@Component
public class DashboardProjectionListener {

    private static final Logger log = LoggerFactory.getLogger(DashboardProjectionListener.class);

    private final CreditViewRepository views;
    private final ProcessedEventRepository processed;
    private final JsonMapper json;

    public DashboardProjectionListener(CreditViewRepository views, ProcessedEventRepository processed, JsonMapper json) {
        this.views = views;
        this.processed = processed;
        this.json = json;
    }

    @KafkaListener(topics = {"${app.topics.requested}", "${app.topics.decided}"}, groupId = "dashboard-view")
    @Transactional
    public void onEvent(ConsumerRecord<String, String> record) {
        JsonNode e = json.readTree(record.value());
        String eventId = e.path("eventId").asString();
        if (processed.existsById(eventId)) {
            log.info("[dashboard] événement {} déjà appliqué : compteurs inchangés", eventId);
            return;
        }
        String reference = e.path("reference").asString();
        CreditView view = views.findById(reference).orElseGet(() -> CreditView.builder().reference(reference).build());
        view.setCustomerId(e.path("customerId").asLong());
        view.setChannel(e.path("channel").asString(null));
        view.setAmount(e.path("amount").asDouble());
        view.setDurationMonths(e.path("durationMonths").asInt());
        view.setCreatedAt(Instants.parse(e.path("createdAt")));
        Instant decidedAt = Instants.parse(e.path("decidedAt"));
        // Les événements d'une même demande arrivent dans l'ordre (même clé = même partition) ;
        // on garde malgré tout le statut le plus avancé.
        if (decidedAt != null || view.getStatus() == null) {
            view.setStatus(e.path("status").asString());
            view.setDecidedAt(decidedAt);
        }
        view.setLastEventAt(Instant.now());
        views.save(view);
        processed.save(ProcessedEvent.builder().eventId(eventId).processedAt(Instant.now()).build());
        log.info("[dashboard] {} {} appliqué à la vue (statut {})", e.path("eventType").asString(), reference, view.getStatus());
    }
}
