package ma.ebank.app.creditservice.entities;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * Code de liaison à usage unique, généré depuis une session Angular authentifiée.
 * Le client l'envoie au bot (/start CODE) : c'est ce qui prouve que le compte Telegram
 * appartient bien à l'utilisateur connecté à E-Bank.
 */
@Entity
@Table(name = "telegram_link_code")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TelegramLinkCode {
    @Id
    @Column(length = 16)
    private String code;

    @Column(nullable = false)
    private Long customerId;
    private String customerUsername;
    private String customerName;

    @Column(nullable = false)
    private Instant expiresAt;
    private Instant usedAt;
}
