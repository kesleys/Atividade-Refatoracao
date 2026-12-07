package com.saas.billing.domain;

import java.util.Objects;

/**
 * Fatura mensal gerada para um cliente.
 *
 * @param customerId identificador do cliente
 * @param amount     valor cobrado
 * @param status     situação da fatura
 */
public record Invoice(String customerId, Money amount, Status status) {

    /** Situações persistidas na tabela {@code invoices}. */
    public enum Status { PAID, FAILED }

    public Invoice {
        Objects.requireNonNull(amount, "amount não pode ser nulo");
        Objects.requireNonNull(status, "status não pode ser nulo");
    }

    /** Regra legada: pagamento aprovado gera fatura {@code PAID}; recusado gera {@code FAILED}. */
    public static Invoice of(String customerId, Money amount, PaymentStatus paymentStatus) {
        return new Invoice(customerId, amount, paymentStatus.isApproved() ? Status.PAID : Status.FAILED);
    }
}
