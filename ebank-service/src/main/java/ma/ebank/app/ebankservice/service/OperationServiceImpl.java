package ma.ebank.app.ebankservice.service;

import ma.ebank.app.ebankservice.entities.AccountOperation;
import ma.ebank.app.ebankservice.entities.BankAccount;
import ma.ebank.app.ebankservice.entities.OperationType;
import ma.ebank.app.ebankservice.exceptions.BusinessException;
import ma.ebank.app.ebankservice.repository.AccountOperationRepository;
import ma.ebank.app.ebankservice.repository.BankAccountRepository;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;

@Service
@Transactional
public class OperationServiceImpl implements OperationService {

    private final BankAccountRepository accountRepository;
    private final AccountOperationRepository operationRepository;

    public OperationServiceImpl(BankAccountRepository accountRepository, AccountOperationRepository operationRepository) {
        this.accountRepository = accountRepository;
        this.operationRepository = operationRepository;
    }

    @Override
    public AccountOperation credit(String accountId, double amount, String description) {
        BankAccount account = account(accountId);
        return apply(account, OperationType.CREDIT, amount, orDefault(description, "Versement"), null);
    }

    @Override
    public AccountOperation debit(String accountId, double amount, String description) {
        BankAccount account = account(accountId);
        checkBalance(account, amount);
        return apply(account, OperationType.DEBIT, amount, orDefault(description, "Retrait"), null);
    }

    @Override
    public List<AccountOperation> transfer(String fromAccountId, String toAccountId, double amount, String description) {
        if (fromAccountId.equals(toAccountId)) {
            throw BusinessException.badRequest("Le compte source et le compte destination doivent être différents");
        }
        BankAccount source = account(fromAccountId);
        BankAccount target = account(toAccountId);
        checkBalance(source, amount);
        // Les deux écritures sont dans la même transaction : tout ou rien
        AccountOperation debit = apply(source, OperationType.DEBIT, amount,
                orDefault(description, "Virement vers •••• " + last4(toAccountId)), toAccountId);
        AccountOperation credit = apply(target, OperationType.CREDIT, amount,
                orDefault(description, "Virement de •••• " + last4(fromAccountId)), fromAccountId);
        return List.of(debit, credit);
    }

    @Override
    @Transactional(readOnly = true)
    @McpTool(description = "Liste les opérations (crédits et débits) d'un compte bancaire, de la plus récente à la plus ancienne")
    public List<AccountOperation> getAccountOperations(
            @McpToolParam(description = "identifiant (UUID) du compte bancaire") String accountId) {
        account(accountId);
        return operationRepository.findByAccountIdOrderByDateDescIdDesc(accountId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AccountOperation> getCustomerOperations(Long customerId) {
        List<String> ids = accountRepository.findByCustomerId(customerId).stream().map(BankAccount::getId).toList();
        return ids.isEmpty() ? List.of() : operationRepository.findByAccountIdInOrderByDateDescIdDesc(ids);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AccountOperation> getAllOperations() {
        return operationRepository.findAllByOrderByDateDescIdDesc();
    }

    @Override
    @Transactional(readOnly = true)
    public Long ownerOf(String accountId) {
        return account(accountId).getCustomerId();
    }

    // ------------------------------------------------------------------

    private BankAccount account(String id) {
        return accountRepository.findById(id)
                .orElseThrow(() -> BusinessException.notFound("Compte introuvable : " + id));
    }

    private void checkBalance(BankAccount account, double amount) {
        if (account.getBalance() < amount) {
            throw BusinessException.badRequest(String.format(
                    "Solde insuffisant : %.2f MAD disponibles, %.2f MAD demandés", account.getBalance(), amount));
        }
    }

    private AccountOperation apply(BankAccount account, OperationType type, double amount, String description,
                                   String relatedAccountId) {
        if (amount <= 0) throw BusinessException.badRequest("Le montant doit être positif");
        double value = round2(amount);
        double newBalance = round2(type == OperationType.CREDIT
                ? account.getBalance() + value
                : account.getBalance() - value);
        account.setBalance(newBalance); // entité gérée par JPA : sauvegardée à la fin de la transaction
        return operationRepository.save(AccountOperation.builder()
                .date(new Date())
                .amount(value)
                .type(type)
                .description(description)
                .accountId(account.getId())
                .balanceAfter(newBalance)
                .relatedAccountId(relatedAccountId)
                .build());
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private static String orDefault(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private static String last4(String id) {
        return id.length() <= 4 ? id : id.substring(id.length() - 4).toUpperCase();
    }
}
