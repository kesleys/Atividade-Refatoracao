package com.saas.billing.infrastructure;

import com.saas.billing.domain.Money;
import com.saas.billing.port.InfrastructureException;
import com.saas.billing.port.NotificationService;
import java.util.Objects;
import org.apache.commons.mail.EmailException;
import org.apache.commons.mail.SimpleEmail;

/** Adaptador SMTP (Apache Commons Email) para a porta {@link NotificationService}. */
public class SmtpNotificationService implements NotificationService {

    private static final String RECEIPT_SUBJECT = "Sua Fatura Mensal";

    private final SmtpConfig config;

    public SmtpNotificationService(SmtpConfig config) {
        this.config = Objects.requireNonNull(config, "config não pode ser nula");
    }

    @Override
    public void sendInvoiceReceipt(String email, Money amount) {
        Objects.requireNonNull(email, "email não pode ser nulo");
        Objects.requireNonNull(amount, "amount não pode ser nulo");
        try {
            SimpleEmail emailSender = new SimpleEmail();
            emailSender.setHostName(config.hostName());
            emailSender.setSmtpPort(config.smtpPort());
            emailSender.setFrom(config.fromAddress());
            emailSender.setSubject(RECEIPT_SUBJECT);
            emailSender.setMsg("Olá! Sua fatura foi processada no valor de R$ " + amount);
            emailSender.addTo(email);
            emailSender.send();
        } catch (EmailException e) {
            throw new InfrastructureException("Erro ao enviar recibo por e-mail para " + email, e);
        }
    }
}
