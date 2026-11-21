package ma.ebank.app.customerservice;

import ma.ebank.app.customerservice.entities.Customer;
import ma.ebank.app.customerservice.service.CustomerService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.util.ArrayList;
import java.util.List;

@SpringBootApplication
public class CustomerServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CustomerServiceApplication.class, args);
    }

    @Bean
    CommandLineRunner commandLineRunner(CustomerService customerService) {
        return args -> {
            // Données de démo uniquement si la base est vide (PostgreSQL conserve les données)
            if (!customerService.getAllCustomers().isEmpty()) return;
            List<String> names = List.of("Mohammed","Amine","Yassine");
            names.forEach(name -> {
                customerService.saveCustomer(Customer.builder()
                        .name(name)
                        .email(name+"@gmail.com")
                        .build());
            });
        };
    }

}
