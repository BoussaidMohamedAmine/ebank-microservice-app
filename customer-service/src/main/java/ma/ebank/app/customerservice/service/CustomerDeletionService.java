package ma.ebank.app.customerservice.service;

import feign.FeignException;
import ma.ebank.app.customerservice.feign.AccountRestClient;
import ma.ebank.app.customerservice.feign.CreditRestClient;
import ma.ebank.app.customerservice.keycloak.KeycloakAdminClient;
import ma.ebank.app.customerservice.repository.CustomerRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Suppression d'un client (rôle ADMIN).
 *
 * Refusée s'il a encore un compte bancaire ou une demande de crédit en attente. Si un des services ne
 * répond pas, rien n'est supprimé. La fiche est effacée en dernier : après une panne au milieu,
 * il suffit de relancer la suppression.
 */
@Service
public class CustomerDeletionService {

    private final CustomerRepository customers;
    private final AccountRestClient accounts;
    private final CreditRestClient credits;
    private final KeycloakAdminClient keycloak;

    public CustomerDeletionService(CustomerRepository customers, AccountRestClient accounts,
                                   CreditRestClient credits, KeycloakAdminClient keycloak) {
        this.customers = customers;
        this.accounts = accounts;
        this.credits = credits;
        this.keycloak = keycloak;
    }

    public void delete(Long customerId) {
        if (!customers.existsById(customerId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Client introuvable : " + customerId);
        }
        checkNoAccount(customerId);
        forgetCredits(customerId);
        keycloak.deleteClientUsers(customerId);
        customers.deleteById(customerId);
    }

    private void checkNoAccount(Long customerId) {
        int count;
        try {
            count = accounts.accountsOfCustomer(customerId).size();
        } catch (RuntimeException e) {
            throw unavailable("des comptes", e);
        }
        if (count > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Suppression refusée : ce client a encore "
                    + (count == 1 ? "un compte bancaire. Supprimez-le d'abord." : count + " comptes bancaires. Supprimez-les d'abord."));
        }
    }

    private void forgetCredits(Long customerId) {
        try {
            credits.forgetCustomer(customerId);
        } catch (FeignException.Conflict e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Suppression refusée : ce client a au moins une demande de crédit en attente. Traitez-la d'abord.");
        } catch (RuntimeException e) {
            throw unavailable("des crédits", e);
        }
    }

    private static ResponseStatusException unavailable(String service, RuntimeException cause) {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Le service " + service + " ne répond pas : le client n'a pas été supprimé. Réessayez dans quelques instants.", cause);
    }
}
