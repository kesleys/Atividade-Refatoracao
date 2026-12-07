package com.saas.billing.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test
    @DisplayName("soma, subtração e multiplicação são exatas (sem erro de ponto flutuante)")
    void arithmeticIsExact() {
        assertEquals(Money.of("0.30"), Money.of(0.1).plus(Money.of(0.2)));
        assertEquals(Money.of("70.00"), Money.of("100").minus(Money.of("30")));
        assertEquals(Money.of("84.9915"), Money.of("99.99").times(new BigDecimal("0.85")));
        assertEquals(Money.of("30.00"), Money.of("10").times(3));
    }

    @Test
    @DisplayName("operações retornam novas instâncias e não alteram o original (imutabilidade)")
    void isImmutable() {
        Money original = Money.of("100.00");

        Money result = original.minus(Money.of("10.00"));

        assertEquals(Money.of("100.00"), original);
        assertEquals(Money.of("90.00"), result);
        assertNotSame(original, result);
    }

    @Test
    @DisplayName("arredonda para centavos com arredondamento comercial (HALF_UP)")
    void roundsToCentsHalfUp() {
        assertEquals(new BigDecimal("84.99"), Money.of("84.9915").roundedToCents().amount());
        assertEquals(new BigDecimal("10.01"), Money.of("10.005").roundedToCents().amount());
        assertEquals(new BigDecimal("10.00"), Money.of("10.004").roundedToCents().amount());
        assertEquals(2, Money.of("7").roundedToCents().amount().scale());
    }

    @Test
    @DisplayName("toString sempre exibe duas casas decimais")
    void toStringHasTwoDecimals() {
        assertEquals("85.00", Money.of(85.0).toString());
        assertEquals("84.99", Money.of("84.9915").toString());
        assertEquals("0.00", Money.ZERO.toString());
    }

    @Test
    @DisplayName("valores negativos viram zero em nonNegative; positivos são mantidos")
    void nonNegative() {
        Money negative = Money.of("-10.00");
        Money positive = Money.of("10.00");

        assertTrue(negative.isNegative());
        assertEquals(Money.ZERO, negative.nonNegative());
        assertFalse(positive.isNegative());
        assertSame(positive, positive.nonNegative());
        assertFalse(Money.ZERO.isNegative());
    }

    @Test
    @DisplayName("igualdade considera o valor numérico, independente da escala")
    void equalityIgnoresScale() {
        assertEquals(Money.of("10.0"), Money.of("10.00"));
        assertEquals(Money.of("10.0").hashCode(), Money.of("10.00").hashCode());
        assertTrue(Money.of("10.00").compareTo(Money.of("9.99")) > 0);
    }

    @Test
    @DisplayName("não aceita valor nulo")
    void rejectsNull() {
        assertThrows(NullPointerException.class, () -> new Money(null));
    }
}
