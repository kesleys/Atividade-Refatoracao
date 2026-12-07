package com.saas.billing.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class PricingCalculatorTest {

    private static final LocalDate NOV_2026 = LocalDate.of(2026, 11, 15);
    private static final LocalDate OCT_2026 = LocalDate.of(2026, 10, 15);

    private final PricingCalculator calculator = new PricingCalculator();

    private static BillingCommand command(
            String basePrice, LocalDate signupDate, int overdueDays, String promoCode, boolean nonProfit) {
        return new BillingCommand("c1", "PRO", Money.of(basePrice), signupDate,
                overdueDays, promoCode, nonProfit, "tok_123");
    }

    @Test
    @DisplayName("preço base sem descontos para cliente com até 12 meses, sem cupom e sem atraso")
    void basePriceWithoutDiscounts() {
        BillingCommand cmd = command("100.00", LocalDate.of(2026, 5, 1), 0, null, false);
        assertEquals(Money.of("100.00"), calculator.calculate(cmd, NOV_2026));
    }

    @Test
    @DisplayName("fidelidade: 12 meses exatos não dá desconto; 13 e 24 meses dão 10%; 25 meses dá 15%")
    void loyaltyDiscountBoundaries() {
        // 12 meses exatos (2025-11 -> 2026-11) -> 0%
        assertEquals(Money.of("100.00"),
                calculator.calculate(command("100.00", LocalDate.of(2025, 11, 1), 0, null, false), NOV_2026));
        // 13 meses (2025-10 -> 2026-11) -> -10%
        assertEquals(Money.of("90.00"),
                calculator.calculate(command("100.00", LocalDate.of(2025, 10, 1), 0, null, false), NOV_2026));
        // 24 meses exatos (2024-11 -> 2026-11) -> ainda -10%
        assertEquals(Money.of("90.00"),
                calculator.calculate(command("100.00", LocalDate.of(2024, 11, 1), 0, null, false), NOV_2026));
        // 25 meses (2024-10 -> 2026-11) -> -15%
        assertEquals(Money.of("85.00"),
                calculator.calculate(command("100.00", LocalDate.of(2024, 10, 1), 0, null, false), NOV_2026));
    }

    @Test
    @DisplayName("ONG recebe 30% de desconto; combinado com fidelidade mantém a ordem do legado")
    void nonProfitDiscountAndLoyaltyOrder() {
        // Apenas ONG: 100 * 0.70 = 70.00
        assertEquals(Money.of("70.00"),
                calculator.calculate(command("100.00", LocalDate.of(2026, 5, 1), 0, null, true), NOV_2026));
        // Fidelidade > 24m (-15% -> 85) e depois ONG (*0.70 -> 59.50)
        assertEquals(Money.of("59.50"),
                calculator.calculate(command("100.00", LocalDate.of(2024, 1, 1), 0, null, true), NOV_2026));
    }

    @Test
    @DisplayName("BLACKFRIDAY subtrai R$ 30 em novembro (case-insensitive) e não tem efeito fora de novembro")
    void blackFridayCoupon() {
        BillingCommand upper = command("100.00", LocalDate.of(2026, 5, 1), 0, "BLACKFRIDAY", false);
        BillingCommand lower = command("100.00", LocalDate.of(2026, 5, 1), 0, "blackfriday", false);

        assertEquals(Money.of("70.00"), calculator.calculate(upper, NOV_2026));
        assertEquals(Money.of("70.00"), calculator.calculate(lower, NOV_2026));
        assertEquals(Money.of("100.00"), calculator.calculate(upper, OCT_2026));
    }

    @Test
    @DisplayName("WELCOME10 aplica 10% para 0 ou 1 mês ativo (e data futura), sem efeito a partir de 2 meses")
    void welcome10Coupon() {
        // 0 mês ativo
        assertEquals(Money.of("90.00"),
                calculator.calculate(command("100.00", LocalDate.of(2026, 11, 1), 0, "WELCOME10", false), NOV_2026));
        // 1 mês ativo (case-insensitive)
        assertEquals(Money.of("90.00"),
                calculator.calculate(command("100.00", LocalDate.of(2026, 10, 1), 0, "welcome10", false), NOV_2026));
        // Data futura (monthsActive = -1 <= 1, comportamento legado preservado)
        assertEquals(Money.of("90.00"),
                calculator.calculate(command("100.00", LocalDate.of(2026, 12, 1), 0, "WELCOME10", false), NOV_2026));
        // 2 meses ativos -> sem efeito
        assertEquals(Money.of("100.00"),
                calculator.calculate(command("100.00", LocalDate.of(2026, 9, 1), 0, "WELCOME10", false), NOV_2026));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "CUPOM_INVALIDO", "SAVE50"})
    @DisplayName("cupons nulos, em branco ou desconhecidos são ignorados")
    void ignoredPromoCodes(String promoCode) {
        BillingCommand cmd = command("100.00", LocalDate.of(2026, 11, 1), 0, promoCode, false);
        assertEquals(Money.of("100.00"), calculator.calculate(cmd, NOV_2026));
    }

    @Test
    @DisplayName("atraso aplica multa de 2% mais juros de 0,1% ao dia sobre o valor calculado")
    void overduePenaltyAndDailyInterest() {
        // 100 + 2% (2.00) + 10 * 0.1% (1.00) = 103.00
        assertEquals(Money.of("103.00"),
                calculator.calculate(command("100.00", LocalDate.of(2026, 5, 1), 10, null, false), NOV_2026));
        // 49.90 com 30 dias -> 49.90 * 1.05 = 52.395 -> arredondamento comercial HALF_UP = 52.40
        assertEquals(Money.of("52.40"),
                calculator.calculate(command("49.90", LocalDate.of(2026, 5, 1), 30, null, false), NOV_2026));
    }

    @Test
    @DisplayName("valor resultante negativo é limitado a zero")
    void negativeResultFloorsAtZero() {
        // 20.00 - 30.00 (BLACKFRIDAY) = -10.00 -> 0.00
        BillingCommand cmd = command("20.00", LocalDate.of(2026, 5, 1), 0, "BLACKFRIDAY", false);
        assertEquals(Money.of("0.00"), calculator.calculate(cmd, NOV_2026));
    }

    @Test
    @DisplayName("combinação de fidelidade + ONG + BLACKFRIDAY + atraso segue exatamente a ordem do legado")
    void combinedRulesPreserveLegacyOrder() {
        // base 200 -> >24m (-15% -> 170) -> ONG (*0.70 -> 119) -> BLACKFRIDAY (-30 -> 89)
        // -> 10 dias atraso (+2% + 1% = *1.03 -> 91.67)
        BillingCommand cmd = command("200.00", LocalDate.of(2024, 1, 1), 10, "BLACKFRIDAY", true);
        assertEquals(Money.of("91.67"), calculator.calculate(cmd, NOV_2026));
    }

    @Test
    @DisplayName("cálculo de meses ativos considera apenas ano e mês, ignorando o dia (regra do legado)")
    void monthsActiveIgnoresDayOfMonth() {
        assertEquals(1, calculator.calculateMonthsActive(LocalDate.of(2026, 10, 31), LocalDate.of(2026, 11, 1)));
    }
}
