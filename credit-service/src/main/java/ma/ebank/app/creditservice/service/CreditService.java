package ma.ebank.app.creditservice.service;

import ma.ebank.app.creditservice.dto.CreditDtos.CreditRequestDto;
import ma.ebank.app.creditservice.dto.CreditDtos.CreditStats;
import ma.ebank.app.creditservice.entities.Channel;
import ma.ebank.app.creditservice.entities.CreditRequest;
import ma.ebank.app.creditservice.entities.CreditStatus;
import ma.ebank.app.creditservice.events.CreditEventPublisher;
import ma.ebank.app.creditservice.repository.CreditRequestRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Year;
import java.time.ZoneId;
import java.util.List;

/**
 * Règles métier des demandes de crédit, communes aux deux canaux de dépôt (Angular et Telegram) :
 * même validation, même rattachement à l'identité vérifiée du client, mêmes événements Kafka.
 */
@Service
@Transactional
public class CreditService {

    public static final double MIN_AMOUNT = 1_000;
    public static final double MAX_AMOUNT = 2_000_000;
    public static final int MIN_DURATION = 6;
    public static final int MAX_DURATION = 360;

    /** Identité vérifiée du demandeur (token Keycloak ou liaison Telegram). */
    public record Applicant(Long customerId, String username, String name) {
    }

    private final CreditRequestRepository repository;
    private final CreditEventPublisher events;
    private final ZoneId zone;

    public CreditService(CreditRequestRepository repository, CreditEventPublisher events,
                         @Value("${app.zone:Africa/Casablanca}") String zone) {
        this.repository = repository;
        this.events = events;
        this.zone = ZoneId.of(zone);
    }

    /** Dépôt : statut « En attente », référence unique, événement CREDIT_REQUESTED (même transaction). */
    public CreditRequestDto submit(Applicant applicant, Double amount, Integer durationMonths, Channel channel) {
        if (applicant == null || applicant.customerId() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Aucun client E-Bank n'est associé à cet utilisateur");
        }
        validate(amount, durationMonths);
        CreditRequest credit = repository.save(CreditRequest.builder()
                .customerId(applicant.customerId())
                .customerUsername(applicant.username())
                .customerName(applicant.name())
                .amount(Math.round(amount * 100.0) / 100.0)
                .durationMonths(durationMonths)
                .channel(channel)
                .status(CreditStatus.PENDING)
                .createdAt(Instant.now())
                .build());
        // La référence s'appuie sur l'identifiant attribué par la base : unique et lisible
        credit.setReference(String.format("CR-%d-%06d", Year.now(zone).getValue(), credit.getId()));
        events.requested(credit);
        return CreditRequestDto.of(credit);
    }

    /** Décision du conseiller : une seule fois, avec un motif ; événement CREDIT_DECIDED (même transaction). */
    public CreditRequestDto decide(String reference, CreditStatus decision, String reason, String decidedBy) {
        if (decision == CreditStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La décision doit être ACCEPTED ou REJECTED");
        }
        CreditRequest credit = find(reference);
        if (credit.getStatus() != CreditStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La demande " + reference + " a déjà été traitée (" + credit.getStatus() + ") : sa décision est définitive");
        }
        credit.setStatus(decision);
        credit.setDecisionReason(reason.trim());
        credit.setDecidedBy(decidedBy);
        credit.setDecidedAt(Instant.now());
        events.decided(credit);
        return CreditRequestDto.of(credit);
    }

    @Transactional(readOnly = true)
    public CreditRequest find(String reference) {
        return repository.findByReference(reference)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Demande introuvable : " + reference));
    }

    @Transactional(readOnly = true)
    public List<CreditRequestDto> ofCustomer(Long customerId) {
        return repository.findByCustomerIdOrderByCreatedAtDesc(customerId).stream().map(CreditRequestDto::of).toList();
    }

    @Transactional(readOnly = true)
    public List<CreditRequestDto> search(CreditStatus status, Channel channel, LocalDate from, LocalDate to) {
        return repository.search(status, channel, start(from), end(to)).stream().map(CreditRequestDto::of).toList();
    }

    /** Un client ne peut être supprimé que si toutes ses demandes ont été traitées (409 sinon). */
    @Transactional(readOnly = true)
    public void checkNoPending(Long customerId) {
        long pending = repository.countByCustomerIdAndStatus(customerId, CreditStatus.PENDING);
        if (pending > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, pending == 1
                    ? "Suppression refusée : ce client a une demande de crédit en attente. Traitez-la d'abord."
                    : "Suppression refusée : ce client a " + pending + " demandes de crédit en attente. Traitez-les d'abord.");
        }
    }

    /** Indicateurs du tableau de bord sur la période de dépôt [from, to] (bornes incluses, facultatives). */
    @Transactional(readOnly = true)
    public CreditStats stats(LocalDate from, LocalDate to) {
        List<CreditRequest> list = repository.search(null, null, start(from), end(to));
        long pending = list.stream().filter(c -> c.getStatus() == CreditStatus.PENDING).count();
        long accepted = list.stream().filter(c -> c.getStatus() == CreditStatus.ACCEPTED).count();
        long rejected = list.stream().filter(c -> c.getStatus() == CreditStatus.REJECTED).count();
        long web = list.stream().filter(c -> c.getChannel() == Channel.WEB).count();
        long telegram = list.stream().filter(c -> c.getChannel() == Channel.TELEGRAM).count();
        Double avg = list.stream()
                .filter(c -> c.getDecidedAt() != null)
                .mapToLong(c -> Duration.between(c.getCreatedAt(), c.getDecidedAt()).getSeconds())
                .average()
                .stream().boxed().findFirst().orElse(null);
        return new CreditStats(pending, accepted, rejected, list.size(), web, telegram,
                avg == null ? null : Math.round(avg));
    }

    private void validate(Double amount, Integer durationMonths) {
        if (amount == null || amount < MIN_AMOUNT || amount > MAX_AMOUNT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Le montant doit être compris entre 1 000 et 2 000 000 MAD");
        }
        if (durationMonths == null || durationMonths < MIN_DURATION || durationMonths > MAX_DURATION) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La durée doit être comprise entre 6 et 360 mois");
        }
    }

    private Instant start(LocalDate from) {
        return from == null ? null : from.atStartOfDay(zone).toInstant();
    }

    private Instant end(LocalDate to) {
        return to == null ? null : to.plusDays(1).atStartOfDay(zone).toInstant();
    }
}
