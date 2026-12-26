package ma.ebank.app.notificationservice.web;

import ma.ebank.app.notificationservice.entities.Notification;
import ma.ebank.app.notificationservice.repository.NotificationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

/** Notifications du client connecté (rôle CLIENT). Le customerId vient du token Keycloak. */
@RestController
@RequestMapping("/notifications")
public class NotificationController {

    private final NotificationRepository notifications;

    public NotificationController(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    @GetMapping("/me")
    public List<Notification> mine(@AuthenticationPrincipal Jwt jwt) {
        return notifications.findByCustomerIdOrderByCreatedAtDesc(customerId(jwt));
    }

    @GetMapping("/me/unread-count")
    public Map<String, Long> unread(@AuthenticationPrincipal Jwt jwt) {
        return Map.of("unread", notifications.countByCustomerIdAndReadFalse(customerId(jwt)));
    }

    @PostMapping("/{id}/read")
    @Transactional
    public Notification markRead(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        Notification n = notifications.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification introuvable"));
        if (!n.getCustomerId().equals(customerId(jwt))) {
            throw new AccessDeniedException("Cette notification appartient à un autre client");
        }
        n.setRead(true);
        return n;
    }

    @PostMapping("/me/read-all")
    @Transactional
    public Map<String, Integer> markAllRead(@AuthenticationPrincipal Jwt jwt) {
        List<Notification> list = notifications.findByCustomerIdOrderByCreatedAtDesc(customerId(jwt));
        list.forEach(n -> n.setRead(true));
        return Map.of("updated", list.size());
    }

    private static Long customerId(Jwt jwt) {
        Object claim = jwt.getClaim("customerId");
        if (claim instanceof Number n) return n.longValue();
        if (claim instanceof String s && s.matches("\\d+")) return Long.parseLong(s);
        throw new AccessDeniedException("Aucun client E-Bank n'est associé à cet utilisateur");
    }
}
