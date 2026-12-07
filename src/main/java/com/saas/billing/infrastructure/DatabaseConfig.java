package com.saas.billing.infrastructure;

import java.util.Objects;

/**
 * Configuração de conexão JDBC externalizada (sem credenciais hard-coded).
 *
 * @param url      URL JDBC do banco
 * @param username usuário do banco
 * @param password senha do banco
 */
public record DatabaseConfig(String url, String username, String password) {

    public DatabaseConfig {
        Objects.requireNonNull(url, "url não pode ser nula");
        Objects.requireNonNull(username, "username não pode ser nulo");
        Objects.requireNonNull(password, "password não pode ser nula");
    }

    /** Carrega as credenciais a partir das variáveis de ambiente do processo. */
    public static DatabaseConfig fromEnvironment() {
        return new DatabaseConfig(
                requireEnv("SAAS_DB_URL"),
                requireEnv("SAAS_DB_USER"),
                requireEnv("SAAS_DB_PASSWORD"));
    }

    private static String requireEnv(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Variável de ambiente obrigatória ausente: " + name);
        }
        return value;
    }
}
