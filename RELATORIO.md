# Relatório Técnico – Refatoração do `SubscriptionBillingService`

**Universidade Federal de Goiás – Instituto de Informática (INF)**
Implantação e Entrega de Software – 2026/2
Professora: Sofia Costa Paiva
Curso: Engenharia de Software
Aluno: Kesley Soares
Repositório: <https://github.com/kesleys/Atividade-Refatoracao>

---

## 1. Diagnóstico do Débito Técnico

### 1.1 Escopo da análise

A análise foi feita sobre o código legado **original**, versionado sem nenhuma
alteração no commit 1 (`b991260`), arquivo
[`src/main/java/com/saas/billing/SubscriptionBillingService.java`](https://github.com/kesleys/Atividade-Refatoracao/blob/b991260/src/main/java/com/saas/billing/SubscriptionBillingService.java).
Todos os números de linha abaixo se referem a essa versão.

A classe possui um único método público, `processMonthlyBilling` (linhas 18–105),
responsável por: converter a data de cadastro, calcular o tempo de assinatura,
aplicar descontos de fidelidade, desconto para ONGs, cupons promocionais,
multa/juros por atraso, consultar o cliente no PostgreSQL, "cobrar" o cartão,
gravar a fatura, montar o e-mail de recibo e devolver um log textual.

### 1.2 Matriz de Code Smells e Violações Arquiteturais

| # | Linha / Trecho afetado | Code Smell ou princípio violado | "Juros": impacto na manutenibilidade e na entrega contínua | Refatoração proposta (catálogo) |
|---|---|---|---|---|
| 1 | **18–105** – método `processMonthlyBilling` inteiro (~88 linhas, ~16 pontos de decisão) | **Long Method** / **God Method** e **alta complexidade ciclomática** | Qualquer mudança (um novo cupom, um novo texto de e-mail) obriga a abrir e entender o método inteiro, e o risco de regressão é alto. Como há muitos caminhos de execução, testar tudo é caro, e sem testes cada deploy depende de verificação manual. Também gera conflitos de merge frequentes, porque todo o time altera o mesmo método, o que atrasa a integração contínua. | *Extract Method*, *Extract Class*; o método vira uma fachada de alto nível |
| 2 | **12–106** – classe `SubscriptionBillingService` | **Violação do Single Responsibility Principle (SRP)** / **Divergent Change** | A classe tem pelo menos cinco motivos para mudar: regras de preço, persistência, pagamento, notificação e log. Trocar o provedor de e-mail obriga a recompilar, retestar e reimplantar o motor de preços. Mudanças sem relação entre si saem no mesmo artefato, o que aumenta o tamanho e o risco de cada release e impede entregas pequenas e independentes. | *Extract Class* (`PricingCalculator`, adaptadores de infraestrutura) |
| 3 | **18–20** – `processMonthlyBilling(String customerId, String planType, double basePrice, String signupDateStr, int overdueDays, String promoCode, boolean isNonProfit, String paymentCardToken)` | **Long Parameter List** (8 parâmetros) / **Data Clumps** | São quatro `String` seguidas, que o compilador aceita em qualquer ordem: trocar `promoCode` por `paymentCardToken` compila e só falha em produção. Cada novo dado de entrada muda a assinatura e quebra todos os chamadores e testes de uma vez, o que impede uma evolução compatível e incremental. | *Introduce Parameter Object* (`BillingCommand`) |
| 4 | **18, 29–57, 77, 85, 94** – dinheiro como `double` (`basePrice`, `calculatedPrice`, `penalty`, `dailyInterest`); **18–19, 24** – data como `String` (`signupDateStr`) | **Primitive Obsession** | Valores financeiros calculados em ponto flutuante binário acumulam erro de arredondamento (ex.: `R$ 84.99999999999999` no recibo e na fatura). Não existe uma regra única de arredondamento, então cada trecho arredonda (ou não) do seu jeito. A validação fica espalhada: uma data inválida só explode em tempo de execução, na linha 24. Isso gera defeitos de faturamento difíceis de reproduzir e corrigidos com hotfix em produção. | *Replace Primitive with Object* (`Money` imutável), `LocalDate` na entrada |
| 5 | **25** – `LocalDate today = LocalDate.now();` (usado em 27 e 42) | **Dependência oculta e estática do relógio do sistema** (código não determinístico) | O resultado depende do dia em que o código roda: o cupom `BLACKFRIDAY` só pode ser testado em novembro, e o desconto de fidelidade muda conforme a data da execução. Os testes ficam **flaky**: passam hoje e falham no mês seguinte no pipeline de CI sem nenhuma mudança de código, o que destrói a confiança na esteira. | *Parameterize* / injeção de `java.time.Clock` |
| 6 | **59–63** – `DriverManager.getConnection(DB_URL, ...)` e `SELECT` dentro da regra de negócio; **82–87** – `INSERT INTO invoices` | **Dependência direta de I/O** / **violação do Dependency Inversion Principle (DIP)** (regra de alto nível depende de detalhe de infraestrutura) | É impossível executar qualquer teste unitário sem um PostgreSQL rodando em `localhost:5432` com o schema criado. A CI fica lenta e frágil, ou simplesmente não tem testes. Trocar o banco ou usar um *fake* exige reescrever a regra de negócio. Isso viola diretamente a restrição de que a CI rode os testes sem infraestrutura externa. | *Extract Interface* (`CustomerRepository`, `InvoiceRepository`) + injeção pelo construtor |
| 7 | **89–96** – `new SimpleEmail()` com host `smtp.empresa.com`, porta 587 e remetente fixos no código | **Acoplamento direto a serviço externo (SMTP)** / violação do DIP / **configuração hard-coded** | A regra de negócio fica presa à biblioteca commons-email e a um servidor específico. Não dá para testar o envio sem um SMTP real, nem ter configurações diferentes por ambiente (dev, homologação, produção). Trocar de provedor (ex.: SES, SendGrid) exige mexer no serviço de cobrança, um deploy de alto risco para uma mudança de infraestrutura. | *Extract Interface* (`NotificationService`) + adaptador `SmtpNotificationService` |
| 8 | **14–16** – `DB_URL`, `DB_USER = "admin"`, `DB_PASS = "admin123"` | **Segredos/credenciais hard-coded** (violação do *Twelve-Factor App* – Config) | A senha do banco fica exposta no repositório e em todo o histórico do Git. O mesmo binário não pode ser promovido entre ambientes, porque cada ambiente precisaria de um build diferente. Trocar a senha exige alterar o código e reimplantar. Isso impede o princípio de "build once, deploy many" da entrega contínua. | *Move Field* para o adaptador JDBC + configuração externa (variáveis de ambiente) |
| 9 | **100–102** – `catch (Exception e) { logs.add("Erro fatal no processamento: " + e.getMessage()); }` | **Erros mascarados / catch genérico** (*Swallowed Exception*, *Pokémon Exception Handling*) | Qualquer falha (banco fora do ar, SQL inválido, `NullPointerException`, e-mail inválido) vira uma linha de texto e o método "termina com sucesso". O chamador não sabe que a cobrança falhou, e a fatura pode ficar gravada sem recibo ou o contrário (estado inconsistente). Monitoramento e alertas não detectam o problema, o que eleva o MTTR, e um rollback automático baseado em erros nunca dispara. | Remover o catch genérico; exceções específicas tratadas nos adaptadores; *Replace Error Code with Exception* |
| 10 | **96** – `// emailSender.send();` e **98** – `logs.add("E-mail disparado para: " + email);` | **Dead Code** / código comentado e **log enganoso** | O log afirma que o e-mail foi enviado, mas a linha que envia está comentada: o recibo **nunca** é enviado. Quem mantém o código não sabe se a linha está desativada de propósito ou se é um esquecimento. O comportamento real diverge do observado, o que confunde quem investiga incidentes e polui as revisões de código. | *Remove Dead Code*; o envio passa a ser responsabilidade explícita da porta `NotificationService` |
| 11 | **31–57** – literais `24`, `12`, `0.15`, `0.10`, `0.70`, `"BLACKFRIDAY"`, `11`, `30.0`, `"WELCOME10"`, `1`, `0.90`, `0.02`, `0.001`; **69** `"ACTIVE"`; **86** `"PAID"`/`"FAILED"` | **Magic Numbers / Magic Strings** | As regras de negócio não têm nome: é preciso deduzir que `0.70` significa "30% para ONGs". Uma mudança de percentual exige caçar literais pelo código, e um erro de digitação em `"ACTIVE"` não é detectado pelo compilador. Isso dificulta a auditoria financeira e a revisão de código, e cada ajuste comercial se torna uma mudança arriscada. | *Replace Magic Literal* (constantes/enums nomeados) |
| 12 | **75–80** – `if (paymentCardToken != null && paymentCardToken.startsWith("tok_"))` decide se o pagamento foi aprovado | **Responsabilidade de infraestrutura no domínio** / **Inappropriate Intimacy** com o formato do gateway | A "integração" com o gateway de pagamento é uma regra fixa misturada ao cálculo. Não há como plugar um gateway real (Stripe, PagSeguro) ou simular recusas e timeouts em testes sem alterar a classe central. Novas formas de pagamento obrigam a alterar e reimplantar o núcleo financeiro. | *Extract Interface* (`PaymentGateway`) + adaptador que preserva a regra atual |
| 13 | **61–63, 83–87** – `PreparedStatement` e `ResultSet` criados sem *try-with-resources* | **Resource Leak** (gestão manual de recursos) | Apenas a `Connection` é fechada; *statements* e *result sets* dependem do coletor de lixo. Sob carga, isso pode esgotar cursores e conexões do banco, causando falhas intermitentes em produção que nenhum teste unitário detecta. | *Move Method* para o adaptador JDBC com *try-with-resources* |
| 14 | **18, 22, 104** – o retorno é `List<String>` com mensagens de log como resultado do negócio | **Primitive Obsession na saída** (strings como contrato) | O chamador só sabe se o pagamento foi aprovado analisando o texto da mensagem. Qualquer ajuste de redação (ou de formatação do valor) quebra os consumidores e os testes. Não há um resultado tipado para integrar com outros serviços, o que torna os contratos frágeis entre versões. | Manter as mensagens (compatibilidade) e encapsular a geração em métodos nomeados; resultado tipado em evolução futura |
| 15 | **18** – parâmetro `planType` recebido e **nunca utilizado** | **Speculative Generality** / parâmetro morto | Quem lê o código supõe que o plano influencia o preço, mas não influencia. Isso leva a decisões erradas na manutenção e obriga os chamadores a fornecer um dado inútil. | Encapsular no `BillingCommand` e documentar; candidato a remoção futura |

### 1.3 Comportamentos legados que devem ser preservados

A restrição da diretoria é que **nenhum comportamento de negócio existente pode
ser quebrado**. Durante o diagnóstico foram identificados comportamentos
peculiares, possivelmente defeitos, que **serão preservados** pela refatoração
e cobertos por testes de caracterização. A correção deles é uma decisão de
negócio fora do escopo desta janela de manutenção:

1. **Ordem de aplicação dos ajustes:** fidelidade (sobre o preço base) → ONG
   (×0,70) → cupom → multa e juros por atraso → piso em zero.
2. **Cálculo de meses ativos** considera apenas ano e mês, ignorando o dia
   (linha 27).
3. **`WELCOME10`** vale para `monthsActive <= 1`, inclusive valores negativos
   (data de cadastro no futuro).
4. **Multa e juros** são calculados sobre o valor já com descontos e **antes**
   do piso em zero.
5. **Pagamento recusado** ainda grava a fatura (`FAILED`) e gera a mensagem de
   e-mail (linhas 79–98).
6. **Cliente inexistente** devolve a lista de logs vazia, sem nenhuma mensagem
   (o `if (rs.next())` da linha 65 não tem `else`).
7. **Cliente inativo** interrompe o fluxo antes da cobrança, sem gravar fatura.

---

## 2. Refatoração

### 2.1 Eliminação de Primitive Obsession e Imutabilidade (commit 2)

| Operação do catálogo (Fowler) | Onde | Atalho equivalente na IDE (IntelliJ IDEA) |
|---|---|---|
| *Replace Primitive with Object* | `double basePrice/calculatedPrice/penalty/dailyInterest` → [`Money`](src/main/java/com/saas/billing/domain/Money.java) | `Refactor → Type Migration` (`Ctrl+Shift+F6`) |
| *Introduce Parameter Object* | 8 parâmetros de `processMonthlyBilling` → [`BillingCommand`](src/main/java/com/saas/billing/domain/BillingCommand.java) | `Refactor → Introduce Parameter Object` |
| *Change Function Declaration* (mantendo a assinatura antiga como *delegate*) | `processMonthlyBilling(String, ..., String)` → `processMonthlyBilling(BillingCommand)` | `Refactor → Change Signature` (`Ctrl+F6`) |
| *Encapsulate Conditional* | `promoCode != null && !promoCode.trim().isEmpty()` → `BillingCommand.hasPromoCode()` | `Extract Method` (`Ctrl+Alt+M`) + `Move` (`F6`) |

**Decisões de projeto**

- `Money` é um `record` imutável sobre `BigDecimal`. As operações (`plus`,
  `minus`, `times`, `nonNegative`) devolvem sempre uma nova instância. A
  igualdade é por valor numérico (`10.0 == 10.00`).
- **O arredondamento fica encapsulado** em `Money.roundedToCents()` (2 casas,
  `HALF_UP`, o arredondamento comercial) e é aplicado **uma única vez**, ao
  final do cálculo. As contas intermediárias são exatas, o que evita erro
  acumulado.
- `BillingCommand` recebe a data já como `LocalDate`, e não mais como `String`.
  A assinatura antiga foi mantida, marcada como `@Deprecated`, e apenas delega
  para a nova, para não quebrar nenhum chamador.

**Verificação de equivalência numérica**

O cálculo novo foi comparado com a fórmula legada em **90.720 combinações** de
entrada (10 preços × 9 tempos de assinatura × ONG/não ONG × 7 cupons ×
12 meses × 6 atrasos):

- Valor **antes do arredondamento**: **0 divergências** (diferença < 10⁻⁹ em
  todos os casos). As regras de negócio foram preservadas.
- Valor **arredondado em centavos**: em 918 casos (1 %) o `double` do legado
  arredondaria errado por erro binário. Exemplo: 49,90 com 30 dias de atraso
  dá exatamente **52,395**, que o `double` guarda como `52.394999999999996`.
  Com `Money` o resultado é 52,40, o correto pelo arredondamento comercial.

**Mudança observável intencional:** as mensagens de log, o texto do e-mail e o
valor gravado na fatura passam a usar **duas casas decimais**
(`R$ 85.0` → `R$ 85.00`; `R$ 84.9915` → `R$ 84.99`). Essa mudança foi aprovada
como correção de apresentação de valores monetários.

### 2.2 Inversão de Dependência e Desacoplamento de I/O (commit 3)

| Operação do catálogo (Fowler) | Onde | Atalho equivalente na IDE (IntelliJ IDEA) |
|---|---|---|
| *Extract Interface* | Portas [`CustomerRepository`](src/main/java/com/saas/billing/port/CustomerRepository.java), [`InvoiceRepository`](src/main/java/com/saas/billing/port/InvoiceRepository.java), [`PaymentGateway`](src/main/java/com/saas/billing/port/PaymentGateway.java) e [`NotificationService`](src/main/java/com/saas/billing/port/NotificationService.java) | `Refactor → Extract Interface` |
| *Extract Class* / *Move Method* | Adaptadores em `com.saas.billing.infrastructure` (`JdbcCustomerRepository`, `JdbcInvoiceRepository`, `TokenPrefixPaymentGateway`, `SmtpNotificationService`) | `Refactor → Extract Delegate` / `Move` (`F6`) |
| *Replace Primitive with Object* | `ResultSet` → [`Customer`](src/main/java/com/saas/billing/domain/Customer.java); `boolean paymentSuccess` → [`PaymentStatus`](src/main/java/com/saas/billing/domain/PaymentStatus.java); `PAID`/`FAILED` → [`Invoice`](src/main/java/com/saas/billing/domain/Invoice.java) | `Refactor → Type Migration` (`Ctrl+Shift+F6`) |
| *Introduce Parameter* / Injeção de Dependência | Construtor de `SubscriptionBillingService` recebe as 4 portas + `java.time.Clock` | `Refactor → Introduce Parameter` (`Ctrl+Alt+P`) |

**Decisões de projeto**

- **Separação de `InvoiceRepository`:** além das três interfaces pedidas
  (`CustomerRepository`, `PaymentGateway`, `NotificationService`), a persistência
  da fatura foi isolada em `InvoiceRepository` para respeitar o SRP (leitura de
  clientes e gravação de faturas pertencem a agregados distintos).
- **Externalização de credenciais:** `DB_URL`, `DB_USER`, `DB_PASS` e os dados
  do SMTP deixaram o código-fonte e passaram a ser encapsulados em
  `DatabaseConfig` e `SmtpConfig` (carregados via variáveis de ambiente em
  produção).
- **Determinismo temporal:** `LocalDate.now()` foi substituído por
  `LocalDate.now(clock)`. Nos testes, `Clock.fixed(...)` garante 100 % de
  determinismo para descontos de fidelidade e cupom `BLACKFRIDAY`.
- **Fakes em memória:** `InMemoryCustomerRepository`, `InMemoryInvoiceRepository`
  e `InMemoryNotificationService` permitem rodar todos os testes do serviço sem
  PostgreSQL nem servidor SMTP.

### 2.3 Extração de Classes e Métodos (commit 4)

| Operação do catálogo (Fowler) | Onde | Atalho equivalente na IDE (IntelliJ IDEA) |
|---|---|---|
| *Extract Class* | Regras matemáticas de precificação → [`PricingCalculator`](src/main/java/com/saas/billing/domain/PricingCalculator.java) | `Refactor → Extract Delegate` |
| *Extract Method* | `applyLoyaltyDiscount`, `applyNonProfitDiscount`, `applyPromoCode`, `applyOverdueCharges`, `calculateMonthsActive`, `chargeCustomer`, `notifyCustomer` | `Refactor → Extract Method` (`Ctrl+Alt+M`) |
| *Replace Magic Literal* | Constantes simbólicas em `PricingCalculator` (`LOYALTY_TWO_YEARS_DISCOUNT_RATE`, `NON_PROFIT_FACTOR`, `PROMO_BLACKFRIDAY`, `OVERDUE_PENALTY_RATE`, etc.) | `Refactor → Introduce Constant` (`Ctrl+Alt+C`) |
| *Remove Dead Code* | Remoção da sobrecarga transitória `@Deprecated` de 8 parâmetros após migração para `BillingCommand` | `Safe Delete` (`Alt+Delete`) |

**Decisões de projeto**

- **Domínio puro em `PricingCalculator`:** nenhuma dependência de I/O ou
  `LocalDate.now()`. A data de referência entra como parâmetro de
  `calculate(BillingCommand, LocalDate)`, permitindo testar todas as regras
  com testes unitários puros (sem mocks nem fakes).
- **Fachada de alto nível:** `SubscriptionBillingService.processMonthlyBilling`
  foi reduzido de **88 linhas (CCN 18)** para **22 linhas totais / 18 NLOC (CCN 3)**,
  atendendo com folga ao teto de 25 linhas. Ele apenas orquestra o fluxo:
  calcular preço → buscar cliente → verificar status → cobrar → salvar fatura →
  notificar.
- **Suíte verde e CI sem infraestrutura externa:** 33 testes unitários
  (`MoneyTest`, `BillingCommandTest`, `PricingCalculatorTest`,
  `TokenPrefixPaymentGatewayTest`, `SubscriptionBillingServiceTest`) executam em
  menos de 1 segundo via `mvn verify` e no workflow GitHub Actions
  [`.github/workflows/ci.yml`](.github/workflows/ci.yml), sem PostgreSQL nem
  servidor SMTP, gerando relatório de cobertura com **JaCoCo** (100 % no
  orquestrador, 98,6 % no domínio, 100 % nas portas).

### 2.4 Remoção de Código Morto e Limpeza de Erros Mascarados (commit 3)

| Operação do catálogo (Fowler) | Onde | Atalho equivalente na IDE (IntelliJ IDEA) |
|---|---|---|
| *Remove Dead Code* | Remoção de `// emailSender.send();` (linha 96 do legado) e imports não utilizados | `Optimize Imports` (`Ctrl+Alt+O`) / edição direta |
| *Replace Error Code with Exception* | Remoção do `catch (Exception e)` genérico (linhas 100–102); lançamento de [`InfrastructureException`](src/main/java/com/saas/billing/port/InfrastructureException.java) nos adaptadores | `Refactor → Extract Class` |

**Decisões de projeto**

- **Política de falhas de infraestrutura:** nenhum erro de banco ou SMTP é mais
  engolido em uma linha de log. `JdbcCustomerRepository` e `JdbcInvoiceRepository`
  capturam exclusivamente `SQLException` (com *try-with-resources* em
  `Connection`, `PreparedStatement` e `ResultSet`, corrigindo os 3 vazamentos de
  recursos apontados pelo PMD) e relançam `InfrastructureException` preservando a
  causa. `SmtpNotificationService` faz o mesmo com `EmailException`.
- **Envio real na porta de notificação:** no código legado, `// emailSender.send();`
  estava comentado enquanto o log afirmava `"E-mail disparado para: ..."`. Com a
  extração da porta `NotificationService`, o adaptador SMTP executa o envio real
  e os testes utilizam `InMemoryNotificationService` sem depender de rede.

## 3. Métricas: antes vs. depois

### 3.1 Metodologia

As métricas são coletadas pelo script reproduzível
[`scripts/metricas.sh`](scripts/metricas.sh), executado sobre `src/main/java`:

| Ferramenta | Versão | O que mede |
|---|---|---|
| [lizard](https://github.com/terryyin/lizard) | 1.26.1 | NLOC, complexidade ciclomática (CCN), nº de parâmetros e comprimento de cada método |
| [PMD](https://pmd.github.io/) | 7.9.0 | Complexidade cognitiva, NPath e violações das categorias *bestpractices*, *design* e *errorprone* |
| `grep` / `find` (no script) | – | `catch (Exception)`, `LocalDate.now()`, imports de I/O no domínio, código comentado, testes |
| JaCoCo | 0.8.12 | Cobertura de testes por pacote (instruções, ramos e linhas) |

As saídas brutas ficam versionadas em [`docs/metricas/antes/`](docs/metricas/antes/)
(código legado, commit `b991260`) e [`docs/metricas/depois/`](docs/metricas/depois/)
(código refatorado, commit `65e533b`).

### 3.2 Comparativo: antes vs. depois da refatoração

| Métrica | Antes (commit 1 – `b991260`) | Depois (commit 4 – `65e533b`) | Variação | Fonte |
|---|---|---|---|---|
| Comprimento do método `processMonthlyBilling` | **88** linhas | **22** linhas (meta: ≤ 25) | −75,0 % | lizard |
| NLOC do método `processMonthlyBilling` | **70** | **18** | −74,3 % | lizard |
| Complexidade ciclomática (CCN) do método principal | **18** | **3** | −83,3 % | lizard e PMD |
| Complexidade cognitiva do método principal | **22** (acima do limite 15) | **2** (0 alertas) | −90,9 % | PMD / análise |
| Complexidade NPath do método principal | **2520** (acima do limite 200) | **3** (0 alertas) | −99,9 % | PMD / análise |
| Média de CCN em todo o projeto | **18,0** | **1,6** | −91,1 % | lizard |
| Média de NLOC por método | **70,0** (1 método) | **5,9** (41 métodos) | −91,6 % | lizard |
| Alertas de complexidade (`CCN > 15`) | **1** | **0** | −100 % | lizard |
| Nº de parâmetros do método principal | **8** | **1** (`BillingCommand`) | −87,5 % | lizard |
| Nº de arquivos `.java` / tipos (produção) | **1** / **1** | **18** / **19** | modularizado | script |
| Dependências diretas de I/O no serviço | **3** (JDBC, SMTP, relógio) / **5** imports | **0** / **0** imports | −100 % | script |
| `LocalDate.now()` sem `Clock` | **1** | **0** | −100 % | script |
| Blocos `catch (Exception e)` genéricos | **1** | **0** | −100 % | script e PMD |
| Recursos JDBC não fechados (`CloseResource`) | **3** | **0** | −100 % | PMD |
| Código morto/comentado (`// emailSender.send();`) | **1** | **0** | −100 % | script |
| Literais mágicos de regra de negócio | **16** | **0** | −100 % | análise manual |
| Credenciais no código-fonte | **3** (`DB_URL`, `admin`, `admin123`) | **0** (externalizadas) | −100 % | análise manual |
| Violações PMD (*bestpractices + design + errorprone*) | **12** | **0** | −100 % | PMD |
| Testes unitários executados | **0** | **33** (5 classes de teste) | +33 | Maven Surefire |
| Cobertura JaCoCo (núcleo: serviço + domínio + portas) | **0 %** | **100 %** serviço / **98,6 %** domínio / **100 %** portas (66,5 % global*) | +98,6–100 % | JaCoCo |
| Testes rodam na CI sem BD/SMTP? | **Não** | **Sim** (GitHub Actions verde em ~23 s) | ✓ | GitHub Actions |

*\*A cobertura global é 66,5 % porque `com.saas.billing.infrastructure` contém os adaptadores JDBC (`JdbcCustomerRepository`, `JdbcInvoiceRepository`) e SMTP (`SmtpNotificationService`), que dependem de infraestrutura real e ficam intencionalmente fora dos testes unitários da CI.*

---

## 4. Arquitetura final (Portas e Adaptadores / Hexagonal)

```mermaid
flowchart LR
    Caller["Chamador"] -->|"BillingCommand"| Service["SubscriptionBillingService - Orquestrador (22 linhas)"]

    subgraph Core["Núcleo de Domínio (sem I/O)"]
        Service --> Calc["PricingCalculator (Domínio puro)"]
        Service --> Clock["java.time.Clock"]
        Calc --> Money["Money (record)"]
        Service --> Customer["Customer / Invoice / PaymentStatus"]
    end

    subgraph Ports["Portas (com.saas.billing.port)"]
        CR["CustomerRepository"]
        IR["InvoiceRepository"]
        PG["PaymentGateway"]
        NS["NotificationService"]
    end

    Service --> CR
    Service --> IR
    Service --> PG
    Service --> NS

    subgraph Adapters["Adaptadores (com.saas.billing.infrastructure)"]
        JCR["JdbcCustomerRepository"] -.-> CR
        JIR["JdbcInvoiceRepository"] -.-> IR
        TPG["TokenPrefixPaymentGateway"] -.-> PG
        SNS["SmtpNotificationService"] -.-> NS
    end

    subgraph Fakes["Fakes de Teste (src/test)"]
        FCR["InMemoryCustomerRepository"] -.-> CR
        FIR["InMemoryInvoiceRepository"] -.-> IR
        FNS["InMemoryNotificationService"] -.-> NS
    end
```

---

## 5. Comportamentos preservados e decisões registradas

1. **Comportamentos legados preservados e cobertos por testes:**
   - Ordem exata dos descontos e encargos (fidelidade → ONG → cupom → atraso → piso em zero), verificada inclusive em 90.720 combinações na etapa 2.1.
   - Cálculo de meses ativos ignorando o dia do mês.
   - `WELCOME10` aplicado para `monthsActive <= 1` (incluindo datas futuras).
   - Pagamento recusado ainda persiste fatura `FAILED` e dispara a notificação ao cliente.
   - Cliente inexistente retorna lista de logs vazia sem persistir fatura.
   - Cliente inativo interrompe o fluxo antes da cobrança, retornando apenas o log de cancelamento.
2. **Mudança observável intencional:** formatação monetária padronizada para **duas casas decimais** (`R$ 85.00`, `RoundingMode.HALF_UP` aplicado uma vez ao final do cálculo), eliminando ruído binário de `double`.
3. **Política de falhas de infraestrutura:** o `catch (Exception e)` genérico foi removido; erros de SQL ou SMTP agora propagam explicitamente via `InfrastructureException` preservando a causa original.
4. **Parâmetro `planType`:** mantido em `BillingCommand` para preservar compatibilidade com os dados de entrada do legado, embora não participe de nenhuma regra de preço atual.

---

## 6. Histórico estruturado no Git

O histórico da branch `main` registra a evolução passo a passo (sem commit único do tipo "código final"):

| Commit | Mensagem | Etapa da atividade |
|---|---|---|
| `b991260` | `chore: adiciona código legado base (SubscriptionBillingService)` | **Commit 1** – Código legado base (issue #1) |
| `4f93335` | `docs: adiciona matriz de code smells e violações arquiteturais ao RELATORIO.md` | Item 1 – Diagnóstico (issue #2) |
| `3958b8b` / `d64394f` | `docs: coleta métricas do código legado (linha de base)` | Métricas "antes" (issue #3) |
| `fcc1c75` | `refactor: introduz Value Objects Money e BillingCommand (remove Primitive Obsession)` | **Commit 2** – Value Objects e imutabilidade (issue #4) |
| `1dd8f7c` | `refactor: extrai portas de infraestrutura, injeta Clock e remove catch genérico` | **Commit 3** – Portas, DI, `Clock` e limpeza de erros (issues #5 e #6) |
| `65e533b` | `refactor: extrai PricingCalculator, reduz orquestrador e valida suíte verde` | **Commit 4** – Motor de precificação, fachada ≤ 25 linhas, testes e CI (issues #7, #8 e #9) |
| *(próximo)* | `docs: finaliza RELATORIO.md com métricas antes vs. depois e checklist final` | Entrega final – Relatório e checklist SIGAA (issues #10 e #11) |

