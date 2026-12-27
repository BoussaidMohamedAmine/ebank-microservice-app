package ma.ebank.app.customerservice.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

/** Comptes bancaires d'un client (ebank-service). */
@FeignClient(name = "ebank-service")
public interface AccountRestClient {

    record AccountRef(String id) {
    }

    @GetMapping("/accounts/customer/{id}")
    List<AccountRef> accountsOfCustomer(@PathVariable("id") Long customerId);
}
