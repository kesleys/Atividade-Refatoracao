package com.saas.billing.domain;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Objeto de comando imutável com os dados de entrada do faturamento mensal.
 *
 * <p>Resultado da refatoração <em>Introduce Parameter Object</em>: substitui os
 * oito parâmetros soltos de {@code processMonthlyBilling}, eliminando a
 * Long Parameter List e o risco de trocar argumentos do mesmo tipo.</p>
 *
 * @param customerId       identificador do cliente
 * @param planType         tipo do plano (recebido, mas ainda sem regra associada no legado)
 * @param basePrice        preço base mensal do plano
 * @param signupDate       data de adesão do cliente
 * @param overdueDays      dias em atraso (0 quando em dia)
 * @param promoCode        cupom promocional (opcional)
 * @param nonProfit        indica se o cliente é uma organização sem fins lucrativos
 * @param paymentCardToken token do cartão de crédito
 */
public record BillingCommand(
        String customerId,
        String planType,
        Money basePrice,
        LocalDate signupDate,
        int overdueDays,
        String promoCode,
        boolean nonProfit,
        String paymentCardToken) {

    public BillingCommand {
        Objects.requireNonNull(basePrice, "basePrice não pode ser nulo");
        Objects.requireNonNull(signupDate, "signupDate não pode ser nulo");
    }

    /** Indica se foi informado um cupom (não nulo e não vazio). */
    public boolean hasPromoCode() {
        return promoCode != null && !promoCode.trim().isEmpty();
    }
}
