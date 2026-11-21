package ma.ebank.app.ebankservice.service;

import ma.ebank.app.ebankservice.entities.AccountOperation;

import java.util.List;

public interface OperationService {
    AccountOperation credit(String accountId, double amount, String description);

    AccountOperation debit(String accountId, double amount, String description);

    /** Virement : un débit sur le compte source + un crédit sur le compte destination. */
    List<AccountOperation> transfer(String fromAccountId, String toAccountId, double amount, String description);

    List<AccountOperation> getAccountOperations(String accountId);

    List<AccountOperation> getCustomerOperations(Long customerId);

    List<AccountOperation> getAllOperations();

    /** Client propriétaire d'un compte (pour les contrôles d'accès). */
    Long ownerOf(String accountId);
}
