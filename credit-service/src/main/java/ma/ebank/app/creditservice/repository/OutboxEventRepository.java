package ma.ebank.app.creditservice.repository;

import ma.ebank.app.creditservice.entities.OutboxEvent;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, String> {

    List<OutboxEvent> findByPublishedAtIsNullOrderByCreatedAtAsc(Limit limit);

    List<OutboxEvent> findByAggregateReferenceOrderByCreatedAtAsc(String reference);
}
