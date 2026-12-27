package ma.ebank.app.creditservice.security;

import ma.ebank.app.creditservice.service.CreditService.Applicant;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Objects;

/** L'utilisateur connecté, tel que décrit par son token Keycloak. */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static Jwt jwt() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken token) return token.getToken();
        throw new AccessDeniedException("Utilisateur non authentifié");
    }

    public static boolean isConseiller() {
        return hasRole("CONSEILLER");
    }

    /** Utilisé par les outils MCP, qui partagent l'adresse /mcp mais pas les mêmes droits. */
    public static void requireRole(String role) {
        if (!hasRole(role)) throw new AccessDeniedException("Accès refusé : cet outil est réservé au rôle " + role);
    }

    private static boolean hasRole(String role) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream().anyMatch(a -> ("ROLE_" + role).equals(a.getAuthority()));
    }

    public static String username() {
        return jwt().getClaimAsString("preferred_username");
    }

    public static Long customerId() {
        Object claim = jwt().getClaim("customerId");
        if (claim instanceof Number n) return n.longValue();
        if (claim instanceof String s && s.matches("\\d+")) return Long.parseLong(s);
        return null;
    }

    /** Identité vérifiée du client connecté (le customerId vient du token, jamais du corps de la requête). */
    public static Applicant applicant() {
        Long customerId = customerId();
        if (customerId == null) throw new AccessDeniedException("Aucun client E-Bank n'est associé à cet utilisateur");
        Jwt jwt = jwt();
        String name = jwt.getClaimAsString("name");
        return new Applicant(customerId, jwt.getClaimAsString("preferred_username"),
                name != null ? name : jwt.getClaimAsString("preferred_username"));
    }

    /** Le conseiller voit tout ; un client uniquement ses propres demandes. */
    public static void checkCustomerAccess(Long ownerCustomerId) {
        if (!isConseiller() && !Objects.equals(customerId(), ownerCustomerId)) {
            throw new AccessDeniedException("Accès refusé : cette demande appartient à un autre client");
        }
    }
}
