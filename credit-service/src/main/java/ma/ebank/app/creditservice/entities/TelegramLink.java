package ma.ebank.app.creditservice.entities;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/** Association d'une conversation Telegram (chatId) à l'identité E-Bank vérifiée d'un client. */
@Entity
@Table(name = "telegram_link", indexes = @Index(columnList = "customerId", unique = true))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TelegramLink {
    @Id
    private Long chatId;

    @Column(nullable = false)
    private Long customerId;
    private String customerUsername;
    private String customerName;
    private String telegramUsername;

    @Column(nullable = false)
    private Instant linkedAt;
}
