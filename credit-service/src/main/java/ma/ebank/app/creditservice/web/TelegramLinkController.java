package ma.ebank.app.creditservice.web;

import ma.ebank.app.creditservice.dto.CreditDtos.LinkCodeDto;
import ma.ebank.app.creditservice.dto.CreditDtos.LinkStatusDto;
import ma.ebank.app.creditservice.security.CurrentUser;
import ma.ebank.app.creditservice.service.TelegramLinkService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** Liaison Telegram depuis une session Angular authentifiée (rôle CLIENT). */
@RestController
@RequestMapping("/telegram")
public class TelegramLinkController {

    private final TelegramLinkService links;

    public TelegramLinkController(TelegramLinkService links) {
        this.links = links;
    }

    /** Génère un code à usage unique, valable 10 minutes, à envoyer au bot : /start CODE */
    @PostMapping("/link-code")
    @ResponseStatus(HttpStatus.CREATED)
    public LinkCodeDto newCode() {
        return links.newCode(CurrentUser.applicant());
    }

    @GetMapping("/link")
    public LinkStatusDto status() {
        return links.status(CurrentUser.applicant().customerId());
    }

    @DeleteMapping("/link")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlink() {
        links.unlink(CurrentUser.applicant().customerId());
    }
}
