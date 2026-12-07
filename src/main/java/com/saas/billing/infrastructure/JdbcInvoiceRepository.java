package com.saas.billing.infrastructure;

import com.saas.billing.domain.Invoice;
import com.saas.billing.port.InfrastructureException;
import com.saas.billing.port.InvoiceRepository;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Objects;

/** Adaptador JDBC para a porta {@link InvoiceRepository}. */
public class JdbcInvoiceRepository implements InvoiceRepository {

    private static final String INSERT_SQL =
            "INSERT INTO invoices(customer_id, amount, status, created_at) VALUES (?, ?, ?, NOW())";

    private final DatabaseConfig config;

    public JdbcInvoiceRepository(DatabaseConfig config) {
        this.config = Objects.requireNonNull(config, "config não pode ser nula");
    }

    @Override
    public void save(Invoice invoice) {
        Objects.requireNonNull(invoice, "invoice não pode ser nula");
        try (Connection conn = DriverManager.getConnection(config.url(), config.username(), config.password());
             PreparedStatement stmt = conn.prepareStatement(INSERT_SQL)) {
            stmt.setString(1, invoice.customerId());
            stmt.setBigDecimal(2, invoice.amount().roundedToCents().amount());
            stmt.setString(3, invoice.status().name());
            stmt.executeUpdate();
        } catch (SQLException e) {
            throw new InfrastructureException("Erro ao persistir fatura do cliente " + invoice.customerId(), e);
        }
    }
}
