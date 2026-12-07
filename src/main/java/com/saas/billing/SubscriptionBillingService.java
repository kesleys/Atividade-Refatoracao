package com.saas.billing;

import com.saas.billing.domain.BillingCommand;
import com.saas.billing.domain.Customer;
import com.saas.billing.domain.Invoice;
import com.saas.billing.domain.Money;
import com.saas.billing.domain.PaymentStatus;
import com.saas.billing.domain.PricingCalculator;
import com.saas.billing.port.CustomerRepository;
import com.saas.billing.port.InvoiceRepository;
import com.saas.billing.port.NotificationService;
import com.saas.billing.port.PaymentGateway;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Orquestrador de alto nível do faturamento mensal de assinaturas. */
public class SubscriptionBillingService {

    private final PricingCalculator pricingCalculator;
    private final CustomerRepository customerRepository;
    private final InvoiceRepository invoiceRepository;
    private final PaymentGateway paymentGateway;
    private final NotificationService notificationService;
    private final Clock clock;

    public SubscriptionBillingService(
            CustomerRepository customerRepository,
            InvoiceRepository invoiceRepository,
            PaymentGateway paymentGateway,
            NotificationService notificationService,
            Clock clock) {
        this(new PricingCalculator(), customerRepository, invoiceRepository, paymentGateway, notificationService, clock);
    }

    public SubscriptionBillingService(
            PricingCalculator pricingCalculator,
            CustomerRepository customerRepository,
            InvoiceRepository invoiceRepository,
            PaymentGateway paymentGateway,
            NotificationService notificationService,
            Clock clock) {
        this.pricingCalculator = Objects.requireNonNull(pricingCalculator, "pricingCalculator não pode ser nulo");
        this.customerRepository = Objects.requireNonNull(customerRepository, "customerRepository não pode ser nulo");
        this.invoiceRepository = Objects.requireNonNull(invoiceRepository, "invoiceRepository não pode ser nulo");
        this.paymentGateway = Objects.requireNonNull(paymentGateway, "paymentGateway não pode ser nulo");
        this.notificationService = Objects.requireNonNull(notificationService, "notificationService não pode ser nulo");
        this.clock = Objects.requireNonNull(clock, "clock não pode ser nulo");
    }

    public List<String> processMonthlyBilling(BillingCommand command) {
        Objects.requireNonNull(command, "command não pode ser nulo");
        List<String> logs = new ArrayList<>();

        Money finalPrice = pricingCalculator.calculate(command, LocalDate.now(clock));
        Optional<Customer> maybeCustomer = customerRepository.findById(command.customerId());
        if (maybeCustomer.isEmpty()) {
            return logs;
        }

        Customer customer = maybeCustomer.get();
        if (!customer.isActive()) {
            logs.add("Cliente inativo. Cobrança cancelada: " + command.customerId());
            return logs;
        }

        PaymentStatus paymentStatus = chargeCustomer(command, finalPrice, logs);
        invoiceRepository.save(Invoice.of(command.customerId(), finalPrice, paymentStatus));
        notifyCustomer(customer, finalPrice, logs);

        return logs;
    }

    private PaymentStatus chargeCustomer(BillingCommand command, Money amount, List<String> logs) {
        PaymentStatus status = paymentGateway.charge(command.paymentCardToken(), amount);
        if (status.isApproved()) {
            logs.add("Pagamento processado com sucesso: R$ " + amount);
        } else {
            logs.add("Falha no pagamento do cartão para: " + command.customerId());
        }
        return status;
    }

    private void notifyCustomer(Customer customer, Money amount, List<String> logs) {
        notificationService.sendInvoiceReceipt(customer.email(), amount);
        logs.add("E-mail disparado para: " + customer.email());
    }
}
