package ma.ebank.app.reportingservice.repository;

import ma.ebank.app.reportingservice.entities.AuditEntry;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuditEntryRepository extends JpaRepository<AuditEntry, Long> {

    boolean existsByEventId(String eventId);

    List<AuditEntry> findByReferenceOrderByOccurredAtAscIdAsc(String reference);

    List<AuditEntry> findAllByOrderByReceivedAtDesc(Limit limit);
}
