package ma.ebank.app.ebankservice.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Objects;

/** Informations sur l'utilisateur connecté, lues dans son token JWT. */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static boolean isConseiller() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_CONSEILLER".equals(a.getAuthority()));
    }

    /** Claim "customerId" du token (null pour un conseiller). */
    public static Long customerId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken token) {
            Object claim = token.getToken().getClaim("customerId");
            if (claim instanceof Number n) return n.longValue();
            if (claim instanceof String s && s.matches("\\d+")) return Long.parseLong(s);
        }
        return null;
    }

    /**
     * Opérations : seul le client TITULAIRE du compte peut agir (le conseiller ne fait que consulter).
     */
    public static void checkAccountOwner(Long accountCustomerId) {
        Long me = customerId();
        if (me == null || !me.equals(accountCustomerId)) {
            throw new AccessDeniedException("Opération refusée : seul le titulaire du compte peut effectuer une opération");
        }
    }

    /** Un conseiller accède à tout ; un client uniquement à ses propres données. */
    public static void checkCustomerAccess(Long customerId) {
        if (!isConseiller() && !Objects.equals(customerId(), customerId)) {
            throw new AccessDeniedException("Accès refusé : ces données appartiennent à un autre client");
        }
    }
}
