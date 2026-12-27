package ma.ebank.app.creditservice.repository;

import ma.ebank.app.creditservice.entities.Channel;
import ma.ebank.app.creditservice.entities.CreditRequest;
import ma.ebank.app.creditservice.entities.CreditStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface CreditRequestRepository extends JpaRepository<CreditRequest, Long> {

    Optional<CreditRequest> findByReference(String reference);

    List<CreditRequest> findByCustomerIdOrderByCreatedAtDesc(Long customerId);

    long countByCustomerIdAndStatus(Long customerId, CreditStatus status);

    /** Filtres optionnels du conseiller : statut, canal, période de dépôt [from, to[. */
    @Query("""
            select c from CreditRequest c
            where (:status is null or c.status = :status)
              and (:channel is null or c.channel = :channel)
              and (cast(:from as timestamp) is null or c.createdAt >= :from)
              and (cast(:to as timestamp) is null or c.createdAt < :to)
            order by c.createdAt desc
            """)
    List<CreditRequest> search(@Param("status") CreditStatus status,
                               @Param("channel") Channel channel,
                               @Param("from") Instant from,
                               @Param("to") Instant to);
}
