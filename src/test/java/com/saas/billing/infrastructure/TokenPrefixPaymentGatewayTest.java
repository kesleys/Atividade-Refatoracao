package com.saas.billing.infrastructure;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.saas.billing.domain.Money;
import com.saas.billing.domain.PaymentStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TokenPrefixPaymentGatewayTest {

    private final TokenPrefixPaymentGateway gateway = new TokenPrefixPaymentGateway();

    @Test
    @DisplayName("aprova tokens iniciados com tok_")
    void approvesValidPrefix() {
        assertEquals(PaymentStatus.APPROVED, gateway.charge("tok_visa_123", Money.of("100.00")));
    }

    @Test
    @DisplayName("recusa tokens nulos, vazios ou sem o prefixo tok_")
    void declinesInvalidTokens() {
        assertEquals(PaymentStatus.DECLINED, gateway.charge(null, Money.of("100.00")));
        assertEquals(PaymentStatus.DECLINED, gateway.charge("", Money.of("100.00")));
        assertEquals(PaymentStatus.DECLINED, gateway.charge("card_123", Money.of("100.00")));
    }
}
