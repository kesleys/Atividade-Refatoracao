package com.saas.billing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.saas.billing.domain.BillingCommand;
import com.saas.billing.domain.Customer;
import com.saas.billing.domain.Invoice;
import com.saas.billing.domain.Money;
import com.saas.billing.fakes.InMemoryCustomerRepository;
import com.saas.billing.fakes.InMemoryInvoiceRepository;
import com.saas.billing.fakes.InMemoryNotificationService;
import com.saas.billing.infrastructure.TokenPrefixPaymentGateway;
import com.saas.billing.port.CustomerRepository;
import com.saas.billing.port.InfrastructureException;
import com.saas.billing.port.NotificationService;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SubscriptionBillingServiceTest {

    private static final Clock FIXED_NOV_2026 =
            Clock.fixed(Instant.parse("2026-11-15T12:00:00Z"), ZoneOffset.UTC);

    private InMemoryCustomerRepository customerRepository;
    private InMemoryInvoiceRepository invoiceRepository;
    private InMemoryNotificationService notificationService;
    private SubscriptionBillingService service;

    @BeforeEach
    void setUp() {
        customerRepository = new InMemoryCustomerRepository();
        invoiceRepository = new InMemoryInvoiceRepository();
        notificationService = new InMemoryNotificationService();
        service = new SubscriptionBillingService(
                customerRepository,
                invoiceRepository,
                new TokenPrefixPaymentGateway(),
                notificationService,
                FIXED_NOV_2026);
    }

    @Test
    @DisplayName("cliente ativo com token válido gera fatura PAID, envia recibo e registra logs")
    void activeCustomerApprovedPayment() {
        customerRepository.put(new Customer("c1", "ana@empresa.com", "ACTIVE"));
        BillingCommand cmd = new BillingCommand(
                "c1", "PRO", Money.of("100.00"), LocalDate.of(2026, 5, 10),
                0, null, false, "tok_abc");

        List<String> logs = service.processMonthlyBilling(cmd);

        assertEquals(List.of(
                "Pagamento processado com sucesso: R$ 100.00",
                "E-mail disparado para: ana@empresa.com"
        ), logs);
        assertEquals(List.of(new Invoice("c1", Money.of("100.00"), Invoice.Status.PAID)),
                invoiceRepository.savedInvoices());
        assertEquals(List.of(new InMemoryNotificationService.SentReceipt("ana@empresa.com", Money.of("100.00"))),
                notificationService.sentReceipts());
    }

    @Test
    @DisplayName("cliente ativo com token inválido gera fatura FAILED e ainda envia recibo (comportamento legado)")
    void activeCustomerDeclinedPayment() {
        customerRepository.put(new Customer("c1", "ana@empresa.com", "active"));
        BillingCommand cmd = new BillingCommand(
                "c1", "PRO", Money.of("100.00"), LocalDate.of(2026, 5, 10),
                0, null, false, "invalido");

        List<String> logs = service.processMonthlyBilling(cmd);

        assertEquals(List.of(
                "Falha no pagamento do cartão para: c1",
                "E-mail disparado para: ana@empresa.com"
        ), logs);
        assertEquals(List.of(new Invoice("c1", Money.of("100.00"), Invoice.Status.FAILED)),
                invoiceRepository.savedInvoices());
        assertEquals(1, notificationService.sentReceipts().size());
    }

    @Test
    @DisplayName("cliente ativo com token nulo gera fatura FAILED e mantém comportamento legado")
    void activeCustomerNullTokenDeclinedPayment() {
        customerRepository.put(new Customer("c1", "ana@empresa.com", "ACTIVE"));
        BillingCommand cmd = new BillingCommand(
                "c1", "PRO", Money.of("100.00"), LocalDate.of(2026, 5, 10),
                0, null, false, null);

        List<String> logs = service.processMonthlyBilling(cmd);

        assertEquals(List.of(
                "Falha no pagamento do cartão para: c1",
                "E-mail disparado para: ana@empresa.com"
        ), logs);
        assertEquals(List.of(new Invoice("c1", Money.of("100.00"), Invoice.Status.FAILED)),
                invoiceRepository.savedInvoices());
    }

    @Test
    @DisplayName("cliente inativo cancela cobrança sem gravar fatura nem enviar e-mail")
    void inactiveCustomerCancelsBilling() {
        customerRepository.put(new Customer("c2", "bob@empresa.com", "SUSPENDED"));
        BillingCommand cmd = new BillingCommand(
                "c2", "PRO", Money.of("100.00"), LocalDate.of(2026, 5, 10),
                0, null, false, "tok_abc");

        List<String> logs = service.processMonthlyBilling(cmd);

        assertEquals(List.of("Cliente inativo. Cobrança cancelada: c2"), logs);
        assertTrue(invoiceRepository.savedInvoices().isEmpty());
        assertTrue(notificationService.sentReceipts().isEmpty());
    }

    @Test
    @DisplayName("cliente inexistente retorna lista de logs vazia sem gravar fatura (comportamento legado)")
    void unknownCustomerReturnsEmptyLogs() {
        BillingCommand cmd = new BillingCommand(
                "nao-existe", "PRO", Money.of("100.00"), LocalDate.of(2026, 5, 10),
                0, null, false, "tok_abc");

        List<String> logs = service.processMonthlyBilling(cmd);

        assertTrue(logs.isEmpty());
        assertTrue(invoiceRepository.savedInvoices().isEmpty());
        assertTrue(notificationService.sentReceipts().isEmpty());
    }

    @Test
    @DisplayName("Clock injetado torna cupom BLACKFRIDAY determinístico em novembro")
    void blackFridayUsesInjectedClock() {
        customerRepository.put(new Customer("c1", "ana@empresa.com", "ACTIVE"));
        BillingCommand cmd = new BillingCommand(
                "c1", "PRO", Money.of("100.00"), LocalDate.of(2026, 5, 10),
                0, "BLACKFRIDAY", false, "tok_abc");

        List<String> logs = service.processMonthlyBilling(cmd);

        assertEquals("Pagamento processado com sucesso: R$ 70.00", logs.get(0));
    }

    @Test
    @DisplayName("falha de infraestrutura no repositório não é mais silenciada por catch genérico")
    void repositoryFailurePropagates() {
        CustomerRepository failingRepo = id -> {
            throw new InfrastructureException("Banco indisponível", new SQLException("connection refused"));
        };
        SubscriptionBillingService serviceWithFailingRepo = new SubscriptionBillingService(
                failingRepo, invoiceRepository, new TokenPrefixPaymentGateway(), notificationService, FIXED_NOV_2026);
        BillingCommand cmd = new BillingCommand(
                "c1", "PRO", Money.of("100.00"), LocalDate.of(2026, 5, 10),
                0, null, false, "tok_abc");

        InfrastructureException ex = assertThrows(InfrastructureException.class,
                () -> serviceWithFailingRepo.processMonthlyBilling(cmd));
        assertTrue(ex.getMessage().contains("Banco indisponível"));
    }

    @Test
    @DisplayName("falha de infraestrutura no envio de e-mail propaga exceção específica")
    void notificationFailurePropagates() {
        customerRepository.put(new Customer("c1", "ana@empresa.com", "ACTIVE"));
        NotificationService failingSmtp = (email, amount) -> {
            throw new InfrastructureException("SMTP offline", new RuntimeException("timeout"));
        };
        SubscriptionBillingService serviceWithFailingSmtp = new SubscriptionBillingService(
                customerRepository, invoiceRepository, new TokenPrefixPaymentGateway(), failingSmtp, FIXED_NOV_2026);
        BillingCommand cmd = new BillingCommand(
                "c1", "PRO", Money.of("100.00"), LocalDate.of(2026, 5, 10),
                0, null, false, "tok_abc");

        assertThrows(InfrastructureException.class, () -> serviceWithFailingSmtp.processMonthlyBilling(cmd));
    }
}
