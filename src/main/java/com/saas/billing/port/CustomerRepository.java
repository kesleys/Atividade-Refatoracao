package com.saas.billing.port;

import com.saas.billing.domain.Customer;
import java.util.Optional;

/** Porta de saída: consulta de clientes. */
public interface CustomerRepository {

    /**
     * Busca o cliente pelo identificador.
     *
     * @return o cliente, ou vazio se não existir
     * @throws InfrastructureException em caso de falha de acesso ao repositório
     */
    Optional<Customer> findById(String customerId);
}
