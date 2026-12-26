package ma.ebank.app.creditservice.repository;

import ma.ebank.app.creditservice.entities.TelegramLink;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TelegramLinkRepository extends JpaRepository<TelegramLink, Long> {

    Optional<TelegramLink> findByCustomerId(Long customerId);

    void deleteByCustomerId(Long customerId);
}
