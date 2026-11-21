package ma.ebank.app.ebankservice.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

/** Une opération sur un compte : crédit (entrée d'argent) ou débit (sortie). */
@Entity
@Table(name = "account_operation", indexes = @Index(columnList = "accountId"))
@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class AccountOperation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Date date;
    private Double amount;
    @Enumerated(EnumType.STRING)
    private OperationType type;
    private String description;
    /** Compte concerné. */
    private String accountId;
    /** Solde du compte juste après l'opération (pratique pour l'historique). */
    private Double balanceAfter;
    /** Pour un virement : l'autre compte (destination d'un débit, origine d'un crédit). */
    private String relatedAccountId;
}
