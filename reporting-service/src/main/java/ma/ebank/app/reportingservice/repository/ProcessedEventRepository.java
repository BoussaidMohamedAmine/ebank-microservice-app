package ma.ebank.app.reportingservice.repository;

import ma.ebank.app.reportingservice.entities.ProcessedEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, String> {

    Optional<ProcessedEvent> findTopByOrderByProcessedAtDesc();
}
