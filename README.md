# SaaS Billing Co. – Atividade Prática: Refatoração

[![CI](https://github.com/kesleys/Atividade-Refatoracao/actions/workflows/ci.yml/badge.svg)](https://github.com/kesleys/Atividade-Refatoracao/actions/workflows/ci.yml)

Universidade Federal de Goiás – Instituto de Informática (INF)
Implantação e Entrega de Software – 2026/2 – Profª Sofia Costa Paiva
Curso: Engenharia de Software

**Aluno:** Kesley Soares

## Sobre

Refatoração do núcleo financeiro da plataforma SaaS Billing Co.
(`SubscriptionBillingService`), pagando o débito técnico sem quebrar o
comportamento de negócio e permitindo que a CI rode os testes unitários
sem depender de infraestrutura externa (banco de dados ou SMTP).

O relatório técnico estará em [`RELATORIO.md`](RELATORIO.md).

## Requisitos

- Java 17+
- Maven 3.9+

## Como compilar e testar

```bash
mvn compile   # compila
mvn test      # executa os testes unitários
```
