package ma.ebank.app.customerservice.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Demandes de crédit et liaison Telegram d'un client (credit-service). */
@FeignClient(name = "credit-service")
public interface CreditRestClient {

    /** 409 si une demande est en attente ; sinon coupe la liaison Telegram. */
    @DeleteMapping("/credits/customers/{id}")
    void forgetCustomer(@PathVariable("id") Long customerId);
}
