package ma.ebank.app.ebankservice;

import ma.ebank.app.ebankservice.entities.BankAccount;
import ma.ebank.app.ebankservice.service.BankAccountService;
import ma.ebank.app.ebankservice.service.OperationService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;

import java.util.ArrayList;
import java.util.List;

@SpringBootApplication
@EnableFeignClients
public class EbankServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(EbankServiceApplication.class, args);
    }

    /** Données de démo, créées uniquement si la base est vide (PostgreSQL conserve les données). */
    @Bean
    CommandLineRunner commandLineRunner(BankAccountService bankAccountService, OperationService operationService) {
        return args -> {
            if (!bankAccountService.getBankAccounts().isEmpty()) return;

            List<BankAccount> created = new ArrayList<>();
            for (long customerId = 1; customerId <= 3; customerId++) {
                for (int j = 0; j < 4; j++) {
                    created.add(bankAccountService.saveBankAccount(BankAccount.builder()
                            .type(Math.random() > 0.5 ? "CURRENT-ACCOUNT" : "SAVING-ACCOUNT")
                            .balance(Math.round((1000 + Math.random() * 30000) * 100) / 100.0)
                            .customerId(customerId)
                            .build()));
                }
            }

            // Quelques opérations par compte pour avoir un historique
            for (BankAccount account : created) {
                operationService.credit(account.getId(), 3000 + Math.random() * 6000, "Salaire");
                operationService.debit(account.getId(), 100 + Math.random() * 700, "Courses supermarché");
                operationService.debit(account.getId(), 150 + Math.random() * 250, "Facture électricité");
            }
            // Un virement entre deux comptes du premier client
            operationService.transfer(created.get(0).getId(), created.get(1).getId(), 500, "Épargne mensuelle");
        };
    }
}
