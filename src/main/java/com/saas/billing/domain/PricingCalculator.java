package com.saas.billing.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Month;
import java.util.Objects;

/**
 * Motor puro de precificação mensal de assinaturas.
 *
 * <p>Extraído de {@code SubscriptionBillingService} (Extract Class): não possui
 * efeitos colaterais de banco, rede ou relógio estático, recebendo a data de
 * referência explicitamente para garantir 100 % de determinismo.</p>
 */
public class PricingCalculator {

    private static final int MONTHS_PER_YEAR = 12;
    private static final int LOYALTY_TWO_YEARS_MONTHS = 24;
    private static final int LOYALTY_ONE_YEAR_MONTHS = 12;
    private static final BigDecimal LOYALTY_TWO_YEARS_DISCOUNT_RATE = new BigDecimal("0.15");
    private static final BigDecimal LOYALTY_ONE_YEAR_DISCOUNT_RATE = new BigDecimal("0.10");

    private static final BigDecimal NON_PROFIT_FACTOR = new BigDecimal("0.70");

    private static final String PROMO_BLACKFRIDAY = "BLACKFRIDAY";
    private static final Money BLACKFRIDAY_DISCOUNT = Money.of("30.00");
    private static final String PROMO_WELCOME10 = "WELCOME10";
    private static final int WELCOME_MAX_MONTHS = 1;
    private static final BigDecimal WELCOME_FACTOR = new BigDecimal("0.90");

    private static final BigDecimal OVERDUE_PENALTY_RATE = new BigDecimal("0.02");
    private static final BigDecimal OVERDUE_DAILY_INTEREST_RATE = new BigDecimal("0.001");

    /**
     * Calcula o valor final da mensalidade preservando a ordem de regras do legado:
     * fidelidade → ONG → cupom → multa/juros por atraso → piso em zero → centavos.
     */
    public Money calculate(BillingCommand command, LocalDate referenceDate) {
        Objects.requireNonNull(command, "command não pode ser nulo");
        Objects.requireNonNull(referenceDate, "referenceDate não pode ser nula");

        int monthsActive = calculateMonthsActive(command.signupDate(), referenceDate);

        Money price = applyLoyaltyDiscount(command.basePrice(), monthsActive);
        price = applyNonProfitDiscount(price, command.nonProfit());
        price = applyPromoCode(price, command, referenceDate, monthsActive);
        price = applyOverdueCharges(price, command.overdueDays());

        return price.nonNegative().roundedToCents();
    }

    /** Preserva a fórmula legada baseada apenas em ano e mês (ignora o dia). */
    int calculateMonthsActive(LocalDate signupDate, LocalDate referenceDate) {
        return (referenceDate.getYear() - signupDate.getYear()) * MONTHS_PER_YEAR
                + referenceDate.getMonthValue() - signupDate.getMonthValue();
    }

    private Money applyLoyaltyDiscount(Money basePrice, int monthsActive) {
        if (monthsActive > LOYALTY_TWO_YEARS_MONTHS) {
            return basePrice.minus(basePrice.times(LOYALTY_TWO_YEARS_DISCOUNT_RATE));
        }
        if (monthsActive > LOYALTY_ONE_YEAR_MONTHS) {
            return basePrice.minus(basePrice.times(LOYALTY_ONE_YEAR_DISCOUNT_RATE));
        }
        return basePrice;
    }

    private Money applyNonProfitDiscount(Money price, boolean nonProfit) {
        return nonProfit ? price.times(NON_PROFIT_FACTOR) : price;
    }

    private Money applyPromoCode(
            Money price, BillingCommand command, LocalDate referenceDate, int monthsActive) {
        if (!command.hasPromoCode()) {
            return price;
        }
        String promoCode = command.promoCode();
        if (PROMO_BLACKFRIDAY.equalsIgnoreCase(promoCode) && referenceDate.getMonth() == Month.NOVEMBER) {
            return price.minus(BLACKFRIDAY_DISCOUNT);
        }
        if (PROMO_WELCOME10.equalsIgnoreCase(promoCode) && monthsActive <= WELCOME_MAX_MONTHS) {
            return price.times(WELCOME_FACTOR);
        }
        return price;
    }

    private Money applyOverdueCharges(Money price, int overdueDays) {
        if (overdueDays <= 0) {
            return price;
        }
        Money penalty = price.times(OVERDUE_PENALTY_RATE);
        Money dailyInterest = price.times(OVERDUE_DAILY_INTEREST_RATE).times(overdueDays);
        return price.plus(penalty).plus(dailyInterest);
    }
}
