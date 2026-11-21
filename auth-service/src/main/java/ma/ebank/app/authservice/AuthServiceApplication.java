package ma.ebank.app.authservice;

import ma.ebank.app.authservice.entities.AppUser;
import ma.ebank.app.authservice.entities.Role;
import ma.ebank.app.authservice.repository.AppUserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.password.PasswordEncoder;

@SpringBootApplication
public class AuthServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuthServiceApplication.class, args);
    }

    /**
     * Comptes de démo (créés seulement si la table est vide) :
     *  - admin / admin123        -> ADMIN
     *  - mohammed, amine, yassine / 1234 -> CLIENT rattachés aux clients 1, 2, 3 de customer-service
     */
    @Bean
    CommandLineRunner seedUsers(AppUserRepository users, PasswordEncoder encoder) {
        return args -> {
            if (users.count() > 0) return;
            users.save(AppUser.builder().username("admin").password(encoder.encode("admin123"))
                    .role(Role.ADMIN).fullName("Administrateur").build());
            String[] names = {"Mohammed", "Amine", "Yassine"};
            for (int i = 0; i < names.length; i++) {
                users.save(AppUser.builder().username(names[i].toLowerCase()).password(encoder.encode("1234"))
                        .role(Role.CLIENT).customerId((long) (i + 1)).fullName(names[i]).build());
            }
        };
    }
}
