package com.saas.billing.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Value Object imutável que representa um valor monetário.
 *
 * <p>Substitui o uso de {@code double} para dinheiro (Primitive Obsession).
 * As operações aritméticas são exatas ({@link BigDecimal}) e sempre retornam
 * uma nova instância. O arredondamento para centavos fica encapsulado em
 * {@link #roundedToCents()}, aplicado uma única vez ao final do cálculo, e é
 * usado na apresentação ({@link #toString()}) e na persistência.</p>
 */
public record Money(BigDecimal amount) implements Comparable<Money> {

    /** Casas decimais de um valor em reais (centavos). */
    public static final int SCALE = 2;

    /** Arredondamento comercial: 0,005 sobe para 0,01. */
    public static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    public static final Money ZERO = new Money(BigDecimal.ZERO);

    public Money {
        Objects.requireNonNull(amount, "amount não pode ser nulo");
    }

    public static Money of(BigDecimal amount) {
        return new Money(amount);
    }

    public static Money of(String amount) {
        return new Money(new BigDecimal(amount));
    }

    /**
     * Converte um {@code double} usando sua representação decimal canônica
     * ({@link BigDecimal#valueOf(double)}), evitando ruído binário (ex.: 0.1).
     */
    public static Money of(double amount) {
        return new Money(BigDecimal.valueOf(amount));
    }

    public Money plus(Money other) {
        return new Money(amount.add(other.amount));
    }

    public Money minus(Money other) {
        return new Money(amount.subtract(other.amount));
    }

    public Money times(BigDecimal factor) {
        return new Money(amount.multiply(factor));
    }

    public Money times(long factor) {
        return times(BigDecimal.valueOf(factor));
    }

    public boolean isNegative() {
        return amount.signum() < 0;
    }

    /** Retorna este valor ou zero, caso seja negativo. */
    public Money nonNegative() {
        return isNegative() ? ZERO : this;
    }

    /** Arredonda para centavos (2 casas, {@link #ROUNDING}). */
    public Money roundedToCents() {
        return new Money(amount.setScale(SCALE, ROUNDING));
    }

    @Override
    public int compareTo(Money other) {
        return amount.compareTo(other.amount);
    }

    /** Igualdade por valor numérico: {@code 10.0} é igual a {@code 10.00}. */
    @Override
    public boolean equals(Object obj) {
        return obj instanceof Money other && amount.compareTo(other.amount) == 0;
    }

    @Override
    public int hashCode() {
        return amount.stripTrailingZeros().hashCode();
    }

    /** Representação com duas casas decimais, ex.: {@code 85.00}. */
    @Override
    public String toString() {
        return amount.setScale(SCALE, ROUNDING).toPlainString();
    }
}
