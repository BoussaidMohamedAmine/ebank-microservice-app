package ma.ebank.app.customerservice.controllers;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ma.ebank.app.customerservice.entities.Customer;
import ma.ebank.app.customerservice.keycloak.KeycloakAdminClient;
import ma.ebank.app.customerservice.security.CurrentUser;
import ma.ebank.app.customerservice.service.CustomerDeletionService;
import ma.ebank.app.customerservice.service.CustomerService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class CustomerRestController {
    private final CustomerService customerService;
    private final KeycloakAdminClient keycloak;
    private final CustomerDeletionService deletion;

    CustomerRestController(CustomerService customerService, KeycloakAdminClient keycloak,
                           CustomerDeletionService deletion) {
        this.customerService = customerService;
        this.keycloak = keycloak;
        this.deletion = deletion;
    }

    /** Identifiants de connexion à créer pour un client. */
    public record AccessRequest(
            @NotBlank(message = "Identifiant obligatoire")
            @Size(min = 3, max = 50, message = "L'identifiant doit faire entre 3 et 50 caractères")
            @Pattern(regexp = "[a-zA-Z0-9._-]+", message = "Identifiant : lettres, chiffres, point, tiret ou souligné uniquement")
            String username,
            @NotBlank(message = "Mot de passe obligatoire")
            @Size(min = 4, message = "Le mot de passe doit faire au moins 4 caractères")
            String password) {
    }

    /** CONSEILLER uniquement (voir SecurityConfig). */
    @GetMapping("/customers")
    public List<Customer> getAllCustomers() {
        return this.customerService.getAllCustomers();
    }

    /** CONSEILLER, ou le client lui-même. */
    @GetMapping("/customers/{id}")
    public Customer getCustomerById(@PathVariable Long id) {
        CurrentUser.checkCustomerAccess(id);
        return this.customerService.getCustomerById(id);
    }

    /** CONSEILLER : création d'un client depuis le formulaire du tableau de bord. */
    @PostMapping("/customers")
    @ResponseStatus(HttpStatus.CREATED)
    public Customer createCustomer(@Valid @RequestBody Customer customer) {
        customer.setId(null);
        return this.customerService.saveCustomer(customer);
    }

    /**
     * CONSEILLER : crée les identifiants Keycloak du client (rôle CLIENT, attribut customerId).
     * Le client pourra ensuite se connecter à Angular et lier son Telegram.
     */
    @PostMapping("/customers/{id}/access")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> createAccess(@PathVariable Long id, @Valid @RequestBody AccessRequest request) {
        Customer customer = customerService.getCustomerById(id);
        String[] names = customer.getName().trim().split("\\s+", 2);
        String firstName = names[0];
        String lastName = names.length > 1 ? names[1] : "Client";
        String username = request.username().trim().toLowerCase();
        String userId = keycloak.createClientUser(username, request.password(), customer.getEmail(),
                firstName, lastName, customer.getId());
        return Map.of("username", username, "keycloakId", userId);
    }

    /**
     * ADMIN uniquement (voir SecurityConfig) : supprime la fiche et l'accès Keycloak du client.
     * 409 s'il a encore un compte bancaire ou une demande de crédit en attente.
     */
    @DeleteMapping("/customers/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCustomer(@PathVariable Long id) {
        deletion.delete(id);
    }
}
