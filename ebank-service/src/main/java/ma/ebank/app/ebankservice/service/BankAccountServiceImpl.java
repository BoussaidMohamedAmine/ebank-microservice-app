package ma.ebank.app.ebankservice.service;

import ma.ebank.app.ebankservice.entities.BankAccount;
import ma.ebank.app.ebankservice.exceptions.BusinessException;
import ma.ebank.app.ebankservice.feign.CustomerRestClient;
import ma.ebank.app.ebankservice.repository.BankAccountRepository;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@Transactional
public class BankAccountServiceImpl implements BankAccountService {
    private final BankAccountRepository bankAccountRepository;
    private final CustomerRestClient customerRestClient;

    public BankAccountServiceImpl(BankAccountRepository bankAccountRepository, CustomerRestClient customerRestClient) {
        this.bankAccountRepository = bankAccountRepository;
        this.customerRestClient = customerRestClient;
    }

    @Override
    @McpTool(description = "get all Bank account")
    public List<BankAccount> getBankAccounts() {
        return bankAccountRepository.findAll();
    }

    @Override
    @McpTool(description = "Liste les comptes bancaires d'un client à partir de son identifiant")
    public List<BankAccount> findByCustomerId(@McpToolParam(description = "identifiant du client") Long customerId) {
        return bankAccountRepository.findByCustomerId(customerId);
    }

    @Override
    @McpTool(description = "Get a Bank account by id ")
    public BankAccount getBankAccountById(@McpToolParam(description = "bank account id") String bankAccountId) {
        BankAccount bankAccount = bankAccountRepository.findById(bankAccountId)
                .orElseThrow(() -> BusinessException.notFound("Compte introuvable : " + bankAccountId));
        bankAccount.setCustomer(customerRestClient.getCustomerById(bankAccount.getCustomerId()));
        return bankAccount;
    }

    @Override
    @McpTool(description = "save Bank Account")
    public BankAccount saveBankAccount(
            @McpToolParam(description = "bank account to save (balance , type , customer id )") BankAccount bankAccount) {
        if (bankAccount.getCustomerId() == null) throw BusinessException.badRequest("customerId obligatoire");
        // Vérifie que le client existe (fallback "NoName" si customer-service est indisponible)
        customerRestClient.getCustomerById(bankAccount.getCustomerId());
        bankAccount.setId(UUID.randomUUID().toString());
        bankAccount.setCreatedAt(new Date());
        if (bankAccount.getBalance() == null) bankAccount.setBalance(0.0);
        bankAccount.setCustomer(null);
        return this.bankAccountRepository.save(bankAccount);
    }

    // Volontairement sans @McpTool : l'assistant IA ne doit pas pouvoir supprimer un compte
    @Override
    public void deleteBankAccount(String bankAccountId) {
        BankAccount account = bankAccountRepository.findById(bankAccountId)
                .orElseThrow(() -> BusinessException.notFound("Compte introuvable : " + bankAccountId));
        if (bankAccountRepository.deleteIfEmpty(bankAccountId) == 0) {
            throw BusinessException.conflict(String.format(Locale.FRANCE,
                    "Suppression refusée : le solde du compte est de %.2f MAD. Il doit être à zéro.", account.getBalance()));
        }
    }
}
