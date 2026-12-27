package ma.ebank.app.creditservice.web;

import jakarta.validation.Valid;
import ma.ebank.app.creditservice.dto.CreditDtos.*;
import ma.ebank.app.creditservice.entities.Channel;
import ma.ebank.app.creditservice.entities.CreditRequest;
import ma.ebank.app.creditservice.entities.CreditStatus;
import ma.ebank.app.creditservice.entities.OutboxEvent;
import ma.ebank.app.creditservice.events.OutboxRelay;
import ma.ebank.app.creditservice.repository.OutboxEventRepository;
import ma.ebank.app.creditservice.security.CurrentUser;
import ma.ebank.app.creditservice.service.CreditService;
import ma.ebank.app.creditservice.service.TelegramLinkService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/** API utilisée par Angular via la gateway (/CREDIT-SERVICE/...). Les droits sont dans SecurityConfig. */
@RestController
public class CreditController {

    private final CreditService credits;
    private final OutboxEventRepository outbox;
    private final OutboxRelay relay;
    private final TelegramLinkService telegram;

    public CreditController(CreditService credits, OutboxEventRepository outbox, OutboxRelay relay,
                            TelegramLinkService telegram) {
        this.credits = credits;
        this.outbox = outbox;
        this.relay = relay;
        this.telegram = telegram;
    }

    // ------------------------------------------------------------------ Client

    /** Dépôt depuis Angular : l'identité vient du token, jamais du corps de la requête. */
    @PostMapping("/credits")
    @ResponseStatus(HttpStatus.CREATED)
    public CreditRequestDto submit(@Valid @RequestBody NewCreditRequest request) {
        return credits.submit(CurrentUser.applicant(), request.amount(), request.durationMonths(), Channel.WEB);
    }

    /** Toutes les demandes du client connecté, quel que soit le canal de dépôt. */
    @GetMapping("/credits/me")
    public List<CreditRequestDto> mine() {
        return credits.ofCustomer(CurrentUser.applicant().customerId());
    }

    // ------------------------------------------------------------------ Client propriétaire ou conseiller

    @GetMapping("/credits/{reference}")
    public CreditRequestDto one(@PathVariable String reference) {
        CreditRequest credit = credits.find(reference);
        CurrentUser.checkCustomerAccess(credit.getCustomerId());
        return CreditRequestDto.of(credit);
    }

    // ------------------------------------------------------------------ Conseiller

    @GetMapping("/credits")
    public List<CreditRequestDto> search(
            @RequestParam(required = false) CreditStatus status,
            @RequestParam(required = false) Channel channel,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return credits.search(status, channel, from, to);
    }

    @GetMapping("/credits/stats")
    public CreditStats stats(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return credits.stats(from, to);
    }

    @PostMapping("/credits/{reference}/decision")
    public CreditRequestDto decide(@PathVariable String reference, @Valid @RequestBody DecisionRequest request) {
        return credits.decide(reference, request.decision(), request.reason(), CurrentUser.username());
    }

    // ------------------------------------------------------------------ Administrateur

    /**
     * Première étape de la suppression d'un client (appelée par customer-service) :
     * 409 s'il a une demande en attente, sinon coupe sa liaison Telegram.
     * Les demandes déjà traitées restent dans l'historique.
     */
    @DeleteMapping("/credits/customers/{customerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void forgetCustomer(@PathVariable Long customerId) {
        credits.checkNoPending(customerId);
        telegram.forget(customerId);
    }

    /** Événements Kafka émis pour une demande (démonstration : identifiants, publication, rejeux). */
    @GetMapping("/credits/{reference}/events")
    public List<OutboxEventDto> events(@PathVariable String reference) {
        credits.find(reference);
        return outbox.findByAggregateReferenceOrderByCreatedAtAsc(reference).stream().map(CreditController::dto).toList();
    }

    /** Démonstration de l'idempotence : republie le même événement (même eventId, même clé). */
    @PostMapping("/credits/events/{eventId}/replay")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public OutboxEventDto replay(@PathVariable String eventId) {
        return dto(relay.replay(eventId));
    }

    private static OutboxEventDto dto(OutboxEvent e) {
        return new OutboxEventDto(e.getEventId(), e.getEventType(), e.getTopic(), e.getAggregateReference(),
                e.getCreatedAt(), e.getPublishedAt(), e.getReplayCount(), e.getLastReplayedAt());
    }
}
