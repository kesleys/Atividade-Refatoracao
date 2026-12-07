package com.saas.billing.port;

import com.saas.billing.domain.Money;

/** Porta de saída: envio de notificações ao cliente. */
public interface NotificationService {

    /**
     * Envia o recibo da fatura mensal.
     *
     * @throws InfrastructureException se o envio falhar
     */
    void sendInvoiceReceipt(String email, Money amount);
}
