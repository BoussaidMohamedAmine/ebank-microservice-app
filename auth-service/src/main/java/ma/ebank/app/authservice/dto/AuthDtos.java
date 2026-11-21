package ma.ebank.app.authservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ma.ebank.app.authservice.entities.AppUser;
import ma.ebank.app.authservice.entities.Role;

/** Objets échangés avec le front. */
public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank(message = "Identifiant obligatoire") String username,
            @NotBlank(message = "Mot de passe obligatoire") String password) {
    }

    public record UserInfo(Long id, String username, String role, Long customerId, String fullName) {
        public static UserInfo of(AppUser u) {
            return new UserInfo(u.getId(), u.getUsername(), u.getRole().name(), u.getCustomerId(), u.getFullName());
        }
    }

    public record LoginResponse(String accessToken, String tokenType, long expiresIn, UserInfo user) {
    }

    public record CreateUserRequest(
            @NotBlank(message = "Identifiant obligatoire")
            @Size(min = 3, max = 50, message = "L'identifiant doit faire entre 3 et 50 caractères")
            String username,
            @NotBlank(message = "Mot de passe obligatoire")
            @Size(min = 4, message = "Le mot de passe doit faire au moins 4 caractères")
            String password,
            @NotNull(message = "Rôle obligatoire") Role role,
            Long customerId,
            String fullName) {
    }

    public record ApiError(int status, String message) {
    }
}
