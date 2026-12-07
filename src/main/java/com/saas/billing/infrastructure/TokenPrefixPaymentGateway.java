package com.saas.billing.infrastructure;

import com.saas.billing.domain.Money;
import com.saas.billing.domain.PaymentStatus;
import com.saas.billing.port.PaymentGateway;
import java.util.Objects;

/**
 * Adaptador de pagamento que preserva a regra do sistema legado:
 * tokens iniciados com {@code tok_} são aprovados; demais são recusados.
 */
public class TokenPrefixPaymentGateway implements PaymentGateway {

    private static final String VALID_TOKEN_PREFIX = "tok_";

    @Override
    public PaymentStatus charge(String cardToken, Money amount) {
        Objects.requireNonNull(amount, "amount não pode ser nulo");
        if (cardToken != null && cardToken.startsWith(VALID_TOKEN_PREFIX)) {
            return PaymentStatus.APPROVED;
        }
        return PaymentStatus.DECLINED;
    }
}
