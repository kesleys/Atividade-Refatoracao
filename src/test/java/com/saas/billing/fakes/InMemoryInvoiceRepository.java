package com.saas.billing.fakes;

import com.saas.billing.domain.Invoice;
import com.saas.billing.port.InvoiceRepository;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Fake em memória de {@link InvoiceRepository} para testes sem PostgreSQL. */
public class InMemoryInvoiceRepository implements InvoiceRepository {

    private final List<Invoice> saved = new ArrayList<>();

    @Override
    public void save(Invoice invoice) {
        saved.add(invoice);
    }

    public List<Invoice> savedInvoices() {
        return Collections.unmodifiableList(saved);
    }
}
