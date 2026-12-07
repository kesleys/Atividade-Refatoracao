package com.saas.billing.port;

/**
 * Falha de infraestrutura (banco de dados, gateway, e-mail) ao executar uma porta.
 *
 * <p>Substitui o antigo bloco genérico de captura de exceções que silenciava
 * falhas de infraestrutura: cada adaptador captura apenas a exceção específica
 * da sua tecnologia e a relança aqui, preservando a causa original para diagnóstico.</p>
 */
public class InfrastructureException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public InfrastructureException(String message, Throwable cause) {
        super(message, cause);
    }
}
