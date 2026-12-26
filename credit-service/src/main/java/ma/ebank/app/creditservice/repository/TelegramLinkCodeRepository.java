package ma.ebank.app.creditservice.repository;

import ma.ebank.app.creditservice.entities.TelegramLinkCode;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TelegramLinkCodeRepository extends JpaRepository<TelegramLinkCode, String> {

    void deleteByCustomerIdAndUsedAtIsNull(Long customerId);
}
