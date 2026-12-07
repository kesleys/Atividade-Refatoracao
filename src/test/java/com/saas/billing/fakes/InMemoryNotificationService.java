package com.saas.billing.fakes;

import com.saas.billing.domain.Money;
import com.saas.billing.port.NotificationService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Fake em memória de {@link NotificationService} para testes sem servidor SMTP. */
public class InMemoryNotificationService implements NotificationService {

    public record SentReceipt(String email, Money amount) {}

    private final List<SentReceipt> sent = new ArrayList<>();

    @Override
    public void sendInvoiceReceipt(String email, Money amount) {
        sent.add(new SentReceipt(email, amount));
    }

    public List<SentReceipt> sentReceipts() {
        return Collections.unmodifiableList(sent);
    }
}
