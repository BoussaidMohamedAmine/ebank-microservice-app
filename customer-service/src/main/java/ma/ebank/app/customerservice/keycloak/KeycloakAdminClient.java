package ma.ebank.app.customerservice.keycloak;

import ma.ebank.app.customerservice.security.ServiceTokenProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.List;
import java.util.Map;

/**
 * Crée les identifiants de connexion d'un client dans Keycloak (API d'administration REST).
 * customer-service s'authentifie avec son compte de service, qui a les rôles
 * realm-management : manage-users, view-users, query-users, view-realm.
 */
@Component
public class KeycloakAdminClient {

    private final RestClient rest = RestClient.create();
    private final ServiceTokenProvider tokens;
    private final String adminBase;

    public KeycloakAdminClient(ServiceTokenProvider tokens,
                               @Value("${keycloak.url}") String keycloakUrl,
                               @Value("${keycloak.realm}") String realm) {
        this.tokens = tokens;
        this.adminBase = keycloakUrl + "/admin/realms/" + realm;
    }

    /**
     * Crée l'utilisateur (rôle CLIENT, attribut customerId) et renvoie son identifiant Keycloak.
     * 409 si l'identifiant existe déjà.
     */
    public String createClientUser(String username, String password, String email,
                                   String firstName, String lastName, Long customerId) {
        Map<String, Object> user = Map.of(
                "username", username,
                "email", email,
                "emailVerified", true,
                "firstName", firstName,
                "lastName", lastName,
                "enabled", true,
                "attributes", Map.of("customerId", List.of(String.valueOf(customerId))),
                "credentials", List.of(Map.of("type", "password", "value", password, "temporary", false)));
        String userId;
        try {
            ResponseEntity<Void> created = rest.post()
                    .uri(adminBase + "/users")
                    .headers(h -> h.setBearerAuth(tokens.token()))
                    .body(user)
                    .retrieve()
                    .toBodilessEntity();
            URI location = created.getHeaders().getLocation();
            if (location == null) throw new IllegalStateException("Keycloak n'a pas renvoyé l'utilisateur créé");
            String path = location.getPath();
            userId = path.substring(path.lastIndexOf('/') + 1);
        } catch (HttpClientErrorException e) {
            throw translate(e, username);
        }

        // Rôle CLIENT
        Map<?, ?> role = rest.get()
                .uri(adminBase + "/roles/CLIENT")
                .headers(h -> h.setBearerAuth(tokens.token()))
                .retrieve()
                .body(Map.class);
        rest.post()
                .uri(adminBase + "/users/" + userId + "/role-mappings/realm")
                .headers(h -> h.setBearerAuth(tokens.token()))
                .body(List.of(role))
                .retrieve()
                .toBodilessEntity();
        return userId;
    }

    private ResponseStatusException translate(HttpClientErrorException e, String username) {
        HttpStatusCode status = e.getStatusCode();
        if (status.value() == 409) {
            return new ResponseStatusException(HttpStatus.CONFLICT,
                    "L'identifiant « " + username + " » ou l'e-mail est déjà utilisé dans Keycloak");
        }
        if (status.value() == 400) {
            return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Keycloak a refusé l'utilisateur : " + e.getResponseBodyAsString());
        }
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Erreur Keycloak (" + status.value() + ")");
    }
}
