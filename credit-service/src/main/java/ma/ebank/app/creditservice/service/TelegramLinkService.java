package ma.ebank.app.creditservice.service;

import ma.ebank.app.creditservice.dto.CreditDtos.LinkCodeDto;
import ma.ebank.app.creditservice.dto.CreditDtos.LinkStatusDto;
import ma.ebank.app.creditservice.entities.TelegramLink;
import ma.ebank.app.creditservice.entities.TelegramLinkCode;
import ma.ebank.app.creditservice.repository.TelegramLinkCodeRepository;
import ma.ebank.app.creditservice.repository.TelegramLinkRepository;
import ma.ebank.app.creditservice.service.CreditService.Applicant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Liaison d'un compte Telegram à l'identité E-Bank :
 * 1. dans Angular (session Keycloak), le client génère un code à usage unique (10 min) ;
 * 2. il l'envoie au bot (/start CODE) ;
 * 3. le bot transmet code + chatId (outil MCP) : la conversation est désormais rattachée au client.
 */
@Service
@Transactional
public class TelegramLinkService {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // sans 0/O ni 1/I
    private static final Duration CODE_VALIDITY = Duration.ofMinutes(10);

    private final TelegramLinkCodeRepository codes;
    private final TelegramLinkRepository links;
    private final String botUsername;
    private final SecureRandom random = new SecureRandom();

    public TelegramLinkService(TelegramLinkCodeRepository codes, TelegramLinkRepository links,
                               @Value("${app.telegram.bot-username:}") String botUsername) {
        this.codes = codes;
        this.links = links;
        this.botUsername = botUsername == null ? "" : botUsername.replace("@", "").trim();
    }

    public LinkCodeDto newCode(Applicant applicant) {
        codes.deleteByCustomerIdAndUsedAtIsNull(applicant.customerId());
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 8; i++) sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        TelegramLinkCode code = codes.save(TelegramLinkCode.builder()
                .code(sb.toString())
                .customerId(applicant.customerId())
                .customerUsername(applicant.username())
                .customerName(applicant.name())
                .expiresAt(Instant.now().plus(CODE_VALIDITY))
                .build());
        String deepLink = botUsername.isEmpty() ? null : "https://t.me/" + botUsername + "?start=" + code.getCode();
        return new LinkCodeDto(code.getCode(), code.getExpiresAt(), botUsername.isEmpty() ? null : botUsername, deepLink);
    }

    @Transactional(readOnly = true)
    public LinkStatusDto status(Long customerId) {
        return links.findByCustomerId(customerId)
                .map(l -> new LinkStatusDto(true, l.getTelegramUsername(), l.getLinkedAt()))
                .orElse(new LinkStatusDto(false, null, null));
    }

    public void unlink(Long customerId) {
        links.deleteByCustomerId(customerId);
    }

    /** Client supprimé : ni sa conversation Telegram ni un code en cours ne doivent rester utilisables. */
    public void forget(Long customerId) {
        links.deleteByCustomerId(customerId);
        codes.deleteByCustomerIdAndUsedAtIsNull(customerId);
    }

    /** Appelé par le bot (outil MCP) quand le client envoie /start CODE. */
    public TelegramLink link(String rawCode, Long chatId, String telegramUsername) {
        String value = rawCode == null ? "" : rawCode.trim().toUpperCase();
        TelegramLinkCode code = codes.findById(value)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Code de liaison invalide"));
        if (code.getUsedAt() != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ce code a déjà été utilisé : générez-en un nouveau dans E-Bank");
        }
        if (Instant.now().isAfter(code.getExpiresAt())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ce code a expiré : générez-en un nouveau dans E-Bank");
        }
        code.setUsedAt(Instant.now());
        // Un client = une conversation Telegram ; une conversation = un client
        links.deleteByCustomerId(code.getCustomerId());
        links.findById(chatId).ifPresent(links::delete);
        links.flush();
        return links.save(TelegramLink.builder()
                .chatId(chatId)
                .customerId(code.getCustomerId())
                .customerUsername(code.getCustomerUsername())
                .customerName(code.getCustomerName())
                .telegramUsername(telegramUsername)
                .linkedAt(Instant.now())
                .build());
    }

    @Transactional(readOnly = true)
    public Optional<Applicant> applicantOf(Long chatId) {
        return links.findById(chatId).map(l -> new Applicant(l.getCustomerId(), l.getCustomerUsername(), l.getCustomerName()));
    }
}
