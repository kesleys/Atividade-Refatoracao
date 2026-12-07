package com.saas.billing.infrastructure;

import com.saas.billing.domain.Customer;
import com.saas.billing.port.CustomerRepository;
import com.saas.billing.port.InfrastructureException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Optional;

/** Adaptador JDBC para a porta {@link CustomerRepository}. */
public class JdbcCustomerRepository implements CustomerRepository {

    private static final String FIND_BY_ID_SQL = "SELECT email, status FROM customers WHERE id = ?";

    private final DatabaseConfig config;

    public JdbcCustomerRepository(DatabaseConfig config) {
        this.config = Objects.requireNonNull(config, "config não pode ser nula");
    }

    @Override
    public Optional<Customer> findById(String customerId) {
        try (Connection conn = DriverManager.getConnection(config.url(), config.username(), config.password());
             PreparedStatement stmt = conn.prepareStatement(FIND_BY_ID_SQL)) {
            stmt.setString(1, customerId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(new Customer(customerId, rs.getString("email"), rs.getString("status")));
            }
        } catch (SQLException e) {
            throw new InfrastructureException("Erro ao consultar cliente " + customerId, e);
        }
    }
}
