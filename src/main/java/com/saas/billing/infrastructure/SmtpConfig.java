package com.saas.billing.infrastructure;

import java.util.Objects;

/**
 * Configuração do servidor SMTP externalizada.
 *
 * @param hostName    endereço do servidor SMTP
 * @param smtpPort    porta SMTP
 * @param fromAddress e-mail remetente
 */
public record SmtpConfig(String hostName, int smtpPort, String fromAddress) {

    public SmtpConfig {
        Objects.requireNonNull(hostName, "hostName não pode ser nulo");
        Objects.requireNonNull(fromAddress, "fromAddress não pode ser nulo");
    }

    /** Carrega a configuração SMTP a partir das variáveis de ambiente. */
    public static SmtpConfig fromEnvironment() {
        String host = requireEnv("SAAS_SMTP_HOST");
        int port = Integer.parseInt(requireEnv("SAAS_SMTP_PORT"));
        String from = requireEnv("SAAS_SMTP_FROM");
        return new SmtpConfig(host, port, from);
    }

    private static String requireEnv(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Variável de ambiente obrigatória ausente: " + name);
        }
        return value;
    }
}
