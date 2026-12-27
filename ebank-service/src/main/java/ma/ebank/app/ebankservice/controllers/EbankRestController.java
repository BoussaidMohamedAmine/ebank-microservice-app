package ma.ebank.app.ebankservice.controllers;

import ma.ebank.app.ebankservice.entities.BankAccount;
import ma.ebank.app.ebankservice.security.CurrentUser;
import ma.ebank.app.ebankservice.service.BankAccountService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class EbankRestController {

    private final BankAccountService bankAccountService;

    public EbankRestController(BankAccountService bankAccountService) {
        this.bankAccountService = bankAccountService;
    }

    /** ADMIN : tous les comptes. */
    @GetMapping("/accounts")
    public List<BankAccount> getBankAccounts() {
        return this.bankAccountService.getBankAccounts();
    }

    /** ADMIN ou propriétaire du compte. */
    @GetMapping("/accounts/{id}")
    public BankAccount getBankAccountById(@PathVariable String id) {
        BankAccount account = this.bankAccountService.getBankAccountById(id);
        CurrentUser.checkCustomerAccess(account.getCustomerId());
        return account;
    }

    /** ADMIN ou le client concerné. */
    @GetMapping("/accounts/customer/{id}")
    public List<BankAccount> getBankAccountByCustomerId(@PathVariable("id") Long customerId) {
        CurrentUser.checkCustomerAccess(customerId);
        return this.bankAccountService.findByCustomerId(customerId);
    }

    /** CLIENT : ses propres comptes. */
    @GetMapping("/me/accounts")
    public List<BankAccount> myAccounts() {
        Long customerId = CurrentUser.customerId();
        if (customerId == null) throw new AccessDeniedException("Aucun client associé à cet utilisateur");
        return this.bankAccountService.findByCustomerId(customerId);
    }

    /** ADMIN : ouverture d'un compte. */
    @PostMapping("/accounts")
    @ResponseStatus(HttpStatus.CREATED)
    public BankAccount saveBankAccount(@RequestBody BankAccount bankAccount) {
        return this.bankAccountService.saveBankAccount(bankAccount);
    }

    /** ADMIN uniquement (voir SecurityConfig) : suppression d'un compte au solde nul, 409 sinon. */
    @DeleteMapping("/accounts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteBankAccount(@PathVariable String id) {
        this.bankAccountService.deleteBankAccount(id);
    }
}
