package ma.enset.security.ebankbot.credit;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CreditMcpGatewayTests {

    @Test
    void keepsOnlyTheUsefulMessage() {
        assertEquals("Code de liaison invalide",
                CreditMcpGateway.cleanError("400 BAD_REQUEST \"Code de liaison invalide\""));
    }

    @Test
    void removesTheRepeatedTechnicalMessage() {
        assertEquals("Code de liaison invalide", CreditMcpGateway.cleanError(
                "400 BAD_REQUEST \"Code de liaison invalide\"\n400 BAD_REQUEST \"Code de liaison invalide\""));
    }

    @Test
    void keepsOtherMessagesAndHandlesEmptyOnes() {
        assertEquals("Erreur inattendue", CreditMcpGateway.cleanError("Erreur inattendue"));
        assertEquals("Opération refusée par le service de crédit", CreditMcpGateway.cleanError(" "));
    }
}
