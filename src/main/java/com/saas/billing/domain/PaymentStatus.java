package com.saas.billing.domain;

/** Resultado de uma tentativa de cobrança no gateway de pagamento. */
public enum PaymentStatus {
    APPROVED,
    DECLINED;

    public boolean isApproved() {
        return this == APPROVED;
    }
}
