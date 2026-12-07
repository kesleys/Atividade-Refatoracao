package com.saas.billing;

import com.saas.billing.domain.BillingCommand;
import com.saas.billing.domain.Customer;
import com.saas.billing.domain.Invoice;
import com.saas.billing.domain.Money;
import com.saas.billing.domain.PaymentStatus;
import com.saas.billing.port.CustomerRepository;
import com.saas.billing.port.InvoiceRepository;
import com.saas.billing.port.NotificationService;
import com.saas.billing.port.PaymentGateway;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class SubscriptionBillingService {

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
        this.customerRepository = Objects.requireNonNull(customerRepository, "customerRepository não pode ser nulo");
        this.invoiceRepository = Objects.requireNonNull(invoiceRepository, "invoiceRepository não pode ser nulo");
        this.paymentGateway = Objects.requireNonNull(paymentGateway, "paymentGateway não pode ser nulo");
        this.notificationService = Objects.requireNonNull(notificationService, "notificationService não pode ser nulo");
        this.clock = Objects.requireNonNull(clock, "clock não pode ser nulo");
    }

    /**
     * Assinatura legada mantida por compatibilidade com os chamadores existentes.
     *
     * @deprecated use {@link #processMonthlyBilling(BillingCommand)}.
     */
    @Deprecated
    public List<String> processMonthlyBilling(String customerId, String planType, double basePrice,
                                             String signupDateStr, int overdueDays, String promoCode,
                                             boolean isNonProfit, String paymentCardToken) {
        return processMonthlyBilling(new BillingCommand(customerId, planType, Money.of(basePrice),
                LocalDate.parse(signupDateStr), overdueDays, promoCode, isNonProfit, paymentCardToken));
    }

    public List<String> processMonthlyBilling(BillingCommand command) {
        Objects.requireNonNull(command, "command não pode ser nulo");

        List<String> logs = new ArrayList<>();

        String customerId = command.customerId();
        LocalDate signupDate = command.signupDate();
        LocalDate today = LocalDate.now(clock);

        int monthsActive = (today.getYear() - signupDate.getYear()) * 12 + (today.getMonthValue() - signupDate.getMonthValue());

        Money basePrice = command.basePrice();
        Money calculatedPrice = basePrice;

        if (monthsActive > 24) {
            calculatedPrice = calculatedPrice.minus(basePrice.times(new BigDecimal("0.15"))); // 15% após 2 anos
        } else if (monthsActive > 12) {
            calculatedPrice = calculatedPrice.minus(basePrice.times(new BigDecimal("0.10"))); // 10% após 1 ano
        }

        if (command.nonProfit()) {
            calculatedPrice = calculatedPrice.times(new BigDecimal("0.70")); // 30% off para ONGs
        }

        if (command.hasPromoCode()) {
            String promoCode = command.promoCode();
            if (promoCode.equalsIgnoreCase("BLACKFRIDAY") && today.getMonthValue() == 11) {
                calculatedPrice = calculatedPrice.minus(Money.of("30.00"));
            } else if (promoCode.equalsIgnoreCase("WELCOME10") && monthsActive <= 1) {
                calculatedPrice = calculatedPrice.times(new BigDecimal("0.90"));
            }
        }

        if (command.overdueDays() > 0) {
            Money penalty = calculatedPrice.times(new BigDecimal("0.02"));
            Money dailyInterest = calculatedPrice.times(new BigDecimal("0.001")).times(command.overdueDays());
            calculatedPrice = calculatedPrice.plus(penalty).plus(dailyInterest);
        }

        Money finalPrice = calculatedPrice.nonNegative().roundedToCents();

        Optional<Customer> maybeCustomer = customerRepository.findById(customerId);
        if (maybeCustomer.isEmpty()) {
            return logs;
        }

        Customer customer = maybeCustomer.get();
        if (!customer.isActive()) {
            logs.add("Cliente inativo. Cobrança cancelada: " + customerId);
            return logs;
        }

        PaymentStatus paymentStatus = paymentGateway.charge(command.paymentCardToken(), finalPrice);
        if (paymentStatus.isApproved()) {
            logs.add("Pagamento processado com sucesso: R$ " + finalPrice);
        } else {
            logs.add("Falha no pagamento do cartão para: " + customerId);
        }

        invoiceRepository.save(Invoice.of(customerId, finalPrice, paymentStatus));

        notificationService.sendInvoiceReceipt(customer.email(), finalPrice);
        logs.add("E-mail disparado para: " + customer.email());

        return logs;
    }
}
