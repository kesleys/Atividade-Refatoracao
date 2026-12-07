package com.saas.billing.fakes;

import com.saas.billing.domain.Customer;
import com.saas.billing.port.CustomerRepository;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Fake em memória de {@link CustomerRepository} para testes sem PostgreSQL. */
public class InMemoryCustomerRepository implements CustomerRepository {

    private final Map<String, Customer> store = new HashMap<>();

    public void put(Customer customer) {
        store.put(customer.id(), customer);
    }

    @Override
    public Optional<Customer> findById(String customerId) {
        return Optional.ofNullable(store.get(customerId));
    }
}
