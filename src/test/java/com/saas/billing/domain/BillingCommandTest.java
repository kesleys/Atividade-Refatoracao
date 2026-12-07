package com.saas.billing.domain;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class BillingCommandTest {

    private static BillingCommand withPromo(String promoCode) {
        return new BillingCommand("c1", "PRO", Money.of("100.00"), LocalDate.of(2026, 1, 10),
                0, promoCode, false, "tok_123");
    }

    @Test
    @DisplayName("cupom nulo, vazio ou só com espaços é considerado ausente (regra do legado)")
    void blankPromoCodeIsAbsent() {
        assertFalse(withPromo(null).hasPromoCode());
        assertFalse(withPromo("").hasPromoCode());
        assertFalse(withPromo("   ").hasPromoCode());
        assertTrue(withPromo("WELCOME10").hasPromoCode());
    }

    @Test
    @DisplayName("preço base e data de adesão são obrigatórios")
    void requiresBasePriceAndSignupDate() {
        assertThrows(NullPointerException.class, () ->
                new BillingCommand("c1", "PRO", null, LocalDate.of(2026, 1, 10), 0, null, false, "tok_1"));
        assertThrows(NullPointerException.class, () ->
                new BillingCommand("c1", "PRO", Money.of("10"), null, 0, null, false, "tok_1"));
    }
}
