package ma.ebank.app.authservice.controllers;

import jakarta.validation.Valid;
import ma.ebank.app.authservice.dto.AuthDtos.*;
import ma.ebank.app.authservice.entities.AppUser;
import ma.ebank.app.authservice.entities.Role;
import ma.ebank.app.authservice.repository.AppUserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final long expirationHours;

    public AuthController(AppUserRepository userRepository, PasswordEncoder passwordEncoder, JwtEncoder jwtEncoder,
                          @Value("${jwt.expiration-hours:8}") long expirationHours) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.expirationHours = expirationHours;
    }

    /** Connexion : vérifie le mot de passe et renvoie un token JWT signé. */
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        AppUser user = userRepository.findByUsername(request.username().trim())
                .filter(u -> passwordEncoder.matches(request.password(), u.getPassword()))
                // Même message que l'utilisateur existe ou non : on ne révèle pas les identifiants valides
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Identifiant ou mot de passe incorrect"));

        Instant now = Instant.now();
        Instant expiresAt = now.plus(expirationHours, ChronoUnit.HOURS);
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer("auth-service")
                .subject(user.getUsername())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .claim("roles", List.of(user.getRole().name()))
                .claim("name", user.getFullName() != null ? user.getFullName() : user.getUsername());
        if (user.getCustomerId() != null) claims.claim("customerId", user.getCustomerId());

        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims.build())).getTokenValue();
        return new LoginResponse(token, "Bearer", expiresAt.getEpochSecond() - now.getEpochSecond(), UserInfo.of(user));
    }

    /** Utilisateur correspondant au token envoyé. */
    @GetMapping("/me")
    public UserInfo me(@AuthenticationPrincipal Jwt jwt) {
        return userRepository.findByUsername(jwt.getSubject())
                .map(UserInfo::of)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur introuvable"));
    }

    /** ADMIN : liste des comptes de connexion. */
    @GetMapping("/users")
    public List<UserInfo> users() {
        return userRepository.findAll().stream().map(UserInfo::of).toList();
    }

    /** ADMIN : créer les identifiants d'un client (ou d'un autre administrateur). */
    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    public UserInfo createUser(@Valid @RequestBody CreateUserRequest request) {
        String username = request.username().trim().toLowerCase();
        if (userRepository.existsByUsername(username)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "L'identifiant « " + username + " » est déjà utilisé");
        }
        if (request.role() == Role.CLIENT && request.customerId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Un utilisateur CLIENT doit être rattaché à un client (customerId)");
        }
        AppUser user = userRepository.save(AppUser.builder()
                .username(username)
                .password(passwordEncoder.encode(request.password()))
                .role(request.role())
                .customerId(request.role() == Role.CLIENT ? request.customerId() : null)
                .fullName(request.fullName())
                .build());
        return UserInfo.of(user);
    }

    // ---------- Erreurs au format {status, message} ----------

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiError> statusError(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode()).body(new ApiError(e.getStatusCode().value(), e.getReason()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> validationError(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getDefaultMessage()).findFirst().orElse("Requête invalide");
        return ResponseEntity.badRequest().body(new ApiError(400, message));
    }
}
