package ma.ebank.app.customerservice.controllers;

import jakarta.validation.Valid;
import ma.ebank.app.customerservice.entities.Customer;
import ma.ebank.app.customerservice.security.CurrentUser;
import ma.ebank.app.customerservice.service.CustomerService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class CustomerRestController {
    private CustomerService customerService;

    CustomerRestController(CustomerService customerService) {
        this.customerService = customerService;
    }

    /** ADMIN uniquement (voir SecurityConfig). */
    @GetMapping("/customers")
    public List<Customer> getAllCustomers() {
        return this.customerService.getAllCustomers();
    }

    /** ADMIN, ou le client lui-même. */
    @GetMapping("/customers/{id}")
    public Customer getCustomerById(@PathVariable Long id) {
        CurrentUser.checkCustomerAccess(id);
        return this.customerService.getCustomerById(id);
    }

    /** ADMIN uniquement : création d'un client depuis le formulaire du tableau de bord. */
    @PostMapping("/customers")
    @ResponseStatus(HttpStatus.CREATED)
    public Customer createCustomer(@Valid @RequestBody Customer customer) {
        customer.setId(null);
        return this.customerService.saveCustomer(customer);
    }
}
