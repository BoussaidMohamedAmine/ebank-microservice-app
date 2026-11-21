package ma.ebank.app.ebankservice.repository;

import ma.ebank.app.ebankservice.entities.AccountOperation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface AccountOperationRepository extends JpaRepository<AccountOperation, Long> {
    List<AccountOperation> findByAccountIdOrderByDateDescIdDesc(String accountId);

    List<AccountOperation> findByAccountIdInOrderByDateDescIdDesc(Collection<String> accountIds);

    List<AccountOperation> findAllByOrderByDateDescIdDesc();
}
