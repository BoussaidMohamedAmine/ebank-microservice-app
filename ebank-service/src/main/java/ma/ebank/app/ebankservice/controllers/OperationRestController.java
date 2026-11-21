package ma.ebank.app.ebankservice.controllers;

import jakarta.validation.Valid;
import ma.ebank.app.ebankservice.dto.OperationRequest;
import ma.ebank.app.ebankservice.dto.TransferRequest;
import ma.ebank.app.ebankservice.entities.AccountOperation;
import ma.ebank.app.ebankservice.security.CurrentUser;
import ma.ebank.app.ebankservice.service.OperationService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class OperationRestController {

    private final OperationService operationService;

    public OperationRestController(OperationService operationService) {
        this.operationService = operationService;
    }

    /** CLIENT titulaire : créditer (verser sur) son compte. */
    @PostMapping("/accounts/{id}/credit")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountOperation credit(@PathVariable String id, @Valid @RequestBody OperationRequest request) {
        CurrentUser.checkAccountOwner(operationService.ownerOf(id));
        return operationService.credit(id, request.amount(), request.description());
    }

    /** CLIENT titulaire : débiter (retirer de) son compte — 400 si solde insuffisant. */
    @PostMapping("/accounts/{id}/debit")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountOperation debit(@PathVariable String id, @Valid @RequestBody OperationRequest request) {
        CurrentUser.checkAccountOwner(operationService.ownerOf(id));
        return operationService.debit(id, request.amount(), request.description());
    }

    /**
     * CLIENT titulaire du compte SOURCE : virement vers n'importe quel compte existant
     * (un de ses autres comptes, ou le compte d'un autre client).
     */
    @PostMapping("/accounts/transfer")
    @ResponseStatus(HttpStatus.CREATED)
    public List<AccountOperation> transfer(@Valid @RequestBody TransferRequest request) {
        CurrentUser.checkAccountOwner(operationService.ownerOf(request.fromAccountId()));
        return operationService.transfer(request.fromAccountId(), request.toAccountId().trim(),
                request.amount(), request.description());
    }

    /** ADMIN ou propriétaire du compte. */
    @GetMapping("/accounts/{id}/operations")
    public List<AccountOperation> accountOperations(@PathVariable String id) {
        CurrentUser.checkCustomerAccess(operationService.ownerOf(id));
        return operationService.getAccountOperations(id);
    }

    /** ADMIN : toutes les opérations. */
    @GetMapping("/operations")
    public List<AccountOperation> allOperations() {
        return operationService.getAllOperations();
    }

    /** CLIENT : les opérations de tous ses comptes. */
    @GetMapping("/me/operations")
    public List<AccountOperation> myOperations() {
        Long customerId = CurrentUser.customerId();
        if (customerId == null) throw new AccessDeniedException("Aucun client associé à cet utilisateur");
        return operationService.getCustomerOperations(customerId);
    }
}
