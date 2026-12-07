package com.saas.billing.port;

import com.saas.billing.domain.Money;
import com.saas.billing.domain.PaymentStatus;

/** Porta de saída: cobrança no cartão de crédito. */
public interface PaymentGateway {

    /**
     * Tenta cobrar o valor no cartão representado pelo token.
     *
     * @return {@link PaymentStatus#APPROVED} ou {@link PaymentStatus#DECLINED}
     * @throws InfrastructureException se o gateway estiver indisponível
     */
    PaymentStatus charge(String cardToken, Money amount);
}
