package com.saas.billing.port;

import com.saas.billing.domain.Invoice;

/** Porta de saída: persistência de faturas. */
public interface InvoiceRepository {

    /**
     * Registra a fatura.
     *
     * @throws InfrastructureException em caso de falha de acesso ao repositório
     */
    void save(Invoice invoice);
}
