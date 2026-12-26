package ma.ebank.app.reportingservice.repository;

import ma.ebank.app.reportingservice.entities.CreditView;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface CreditViewRepository extends JpaRepository<CreditView, String> {

    @Query("""
            select v from CreditView v
            where (cast(:from as timestamp) is null or v.createdAt >= :from)
              and (cast(:to as timestamp) is null or v.createdAt < :to)
            """)
    List<CreditView> inPeriod(@Param("from") Instant from, @Param("to") Instant to);
}
