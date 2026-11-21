package ma.ebank.app.ebankservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Corps de POST /accounts/transfer : virement d'un compte vers un autre. */
public record TransferRequest(
        @NotBlank(message = "Compte source obligatoire")
        String fromAccountId,
        @NotBlank(message = "Compte destination obligatoire")
        String toAccountId,
        @NotNull(message = "Le montant est obligatoire")
        @Positive(message = "Le montant doit être positif")
        Double amount,
        @Size(max = 255, message = "Description trop longue (255 caractères max)")
        String description) {
}
