package ma.ebank.app.reportingservice.web;

import ma.ebank.app.reportingservice.entities.AuditEntry;
import ma.ebank.app.reportingservice.entities.CreditView;
import ma.ebank.app.reportingservice.repository.AuditEntryRepository;
import ma.ebank.app.reportingservice.repository.CreditViewRepository;
import ma.ebank.app.reportingservice.repository.ProcessedEventRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Limit;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/** API du conseiller (rôle CONSEILLER) : journal d'audit et tableau de bord alimenté par Kafka. */
@RestController
public class ReportingController {

    /** Mêmes indicateurs que credit-service, mais calculés à partir des événements Kafka. */
    public record DashboardStats(long pending, long accepted, long rejected, long total, long web, long telegram,
                                 Long averageDecisionSeconds, long processedEvents, Instant lastEventAt) {
    }

    private final AuditEntryRepository audit;
    private final CreditViewRepository views;
    private final ProcessedEventRepository processed;
    private final ZoneId zone;

    public ReportingController(AuditEntryRepository audit, CreditViewRepository views, ProcessedEventRepository processed,
                               @Value("${app.zone:Africa/Casablanca}") String zone) {
        this.audit = audit;
        this.views = views;
        this.processed = processed;
        this.zone = ZoneId.of(zone);
    }

    /** Historique complet (dépôt, décision) d'une demande, par référence. */
    @GetMapping("/audit/{reference}")
    public List<AuditEntry> history(@PathVariable String reference) {
        return audit.findByReferenceOrderByOccurredAtAscIdAsc(reference.trim().toUpperCase());
    }

    /** Derniers événements journalisés, toutes demandes confondues. */
    @GetMapping("/audit")
    public List<AuditEntry> recent(@RequestParam(defaultValue = "50") int limit) {
        return audit.findAllByOrderByReceivedAtDesc(Limit.of(Math.min(Math.max(limit, 1), 200)));
    }

    @GetMapping("/dashboard/stats")
    public DashboardStats stats(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        List<CreditView> list = views.inPeriod(
                from == null ? null : from.atStartOfDay(zone).toInstant(),
                to == null ? null : to.plusDays(1).atStartOfDay(zone).toInstant());
        Double avg = list.stream()
                .filter(v -> v.getDecidedAt() != null && v.getCreatedAt() != null)
                .mapToLong(v -> Duration.between(v.getCreatedAt(), v.getDecidedAt()).getSeconds())
                .average().stream().boxed().findFirst().orElse(null);
        return new DashboardStats(
                count(list, "PENDING"), count(list, "ACCEPTED"), count(list, "REJECTED"), list.size(),
                list.stream().filter(v -> "WEB".equals(v.getChannel())).count(),
                list.stream().filter(v -> "TELEGRAM".equals(v.getChannel())).count(),
                avg == null ? null : Math.round(avg),
                processed.count(),
                processed.findTopByOrderByProcessedAtDesc().map(p -> p.getProcessedAt()).orElse(null));
    }

    private static long count(List<CreditView> list, String status) {
        return list.stream().filter(v -> status.equals(v.getStatus())).count();
    }
}
