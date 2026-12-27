package ma.ebank.app.ebankservice.repository;

import ma.ebank.app.ebankservice.entities.BankAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BankAccountRepository extends JpaRepository<BankAccount, String> {
    List<BankAccount> findByCustomerId(Long customerId);

    /**
     * Supprime le compte seulement si son solde est nul (0 ligne supprimée sinon).
     * La condition est dans la requête : un versement simultané ne peut pas être perdu.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from BankAccount a where a.id = :id and a.balance = 0")
    int deleteIfEmpty(@Param("id") String id);

}
