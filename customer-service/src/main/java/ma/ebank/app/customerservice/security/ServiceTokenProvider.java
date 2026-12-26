package ma.ebank.app.customerservice.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.Map;

/**
 * Token "de service" obtenu auprès de Keycloak avec le flux OAuth2 client_credentials.
 * Utilisé quand le service appelle un autre composant en son propre nom (pas au nom d'un utilisateur).
 * Le token est gardé en cache jusqu'à 30 s avant son expiration.
 */
@Component
public class ServiceTokenProvider {

    private final RestClient rest = RestClient.create();
    private final String tokenUri;
    private final String clientId;
    private final String clientSecret;

    private String token;
    private Instant expiresAt = Instant.EPOCH;

    public ServiceTokenProvider(@Value("${keycloak.token-uri}") String tokenUri,
                                @Value("${keycloak.client-id}") String clientId,
                                @Value("${keycloak.client-secret}") String clientSecret) {
        this.tokenUri = tokenUri;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    @SuppressWarnings("unchecked")
    public synchronized String token() {
        if (token != null && Instant.now().isBefore(expiresAt.minusSeconds(30))) return token;
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        Map<String, Object> response = rest.post()
                .uri(tokenUri)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(Map.class);
        if (response == null || response.get("access_token") == null) {
            throw new IllegalStateException("Keycloak n'a pas renvoyé de token de service");
        }
        token = (String) response.get("access_token");
        long expiresIn = response.get("expires_in") instanceof Number n ? n.longValue() : 60;
        expiresAt = Instant.now().plusSeconds(expiresIn);
        return token;
    }
}
