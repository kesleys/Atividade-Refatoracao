package com.saas.billing.domain;

import java.util.Objects;

/**
 * Dados do cliente necessários ao faturamento.
 *
 * @param id     identificador do cliente
 * @param email  e-mail para envio do recibo
 * @param status situação cadastral (ex.: {@code ACTIVE})
 */
public record Customer(String id, String email, String status) {

    private static final String ACTIVE = "ACTIVE";

    public Customer {
        Objects.requireNonNull(id, "id não pode ser nulo");
    }

    /** Regra legada: apenas clientes com status {@code ACTIVE} (sem diferenciar maiúsculas) são cobrados. */
    public boolean isActive() {
        return ACTIVE.equalsIgnoreCase(status);
    }
}
