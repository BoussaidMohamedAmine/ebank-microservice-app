package ma.enset.security.ebankbot.credit;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Brouillons de demandes en attente de confirmation, EN MÉMOIRE du bot uniquement.
 *
 * Tant que le client n'a pas confirmé explicitement, rien n'est envoyé au service de crédit :
 * un échange interrompu (pas de réponse, « Annuler », brouillon expiré après 10 minutes)
 * ne crée donc aucune demande.
 */
@Component
public class CreditDraftStore {

    public static final Duration VALIDITY = Duration.ofMinutes(10);

    public record Draft(String id, long chatId, double amount, int durationMonths, Instant createdAt) {
        boolean expired() {
            return Instant.now().isAfter(createdAt.plus(VALIDITY));
        }
    }

    private final Map<Long, Draft> drafts = new ConcurrentHashMap<>();

    /** Un seul brouillon par conversation : un nouveau récapitulatif remplace le précédent. */
    public Draft put(long chatId, double amount, int durationMonths) {
        Draft draft = new Draft(UUID.randomUUID().toString().substring(0, 8), chatId, amount, durationMonths, Instant.now());
        drafts.put(chatId, draft);
        return draft;
    }

    public Optional<Draft> current(long chatId) {
        Draft d = drafts.get(chatId);
        if (d == null) return Optional.empty();
        if (d.expired()) {
            drafts.remove(chatId);
            return Optional.empty();
        }
        return Optional.of(d);
    }

    /** Retire et renvoie le brouillon s'il correspond à l'identifiant (bouton cliqué) et n'a pas expiré. */
    public Optional<Draft> take(long chatId, String draftId) {
        Optional<Draft> d = current(chatId).filter(x -> draftId == null || x.id().equals(draftId));
        d.ifPresent(x -> drafts.remove(chatId));
        return d;
    }

    public void cancel(long chatId) {
        drafts.remove(chatId);
    }
}
