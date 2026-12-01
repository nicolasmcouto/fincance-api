# Dia 22 (pendência): DTOs de resposta

> **Fase 2, item 3 da fila.** Fecha o dia 22 (Controllers REST e DTOs), que tinha ficado 🟡.
> **Data:** 30/11/2026 · **Branch:** `estudo/22-dtos-de-resposta` (sai da branch do item 2)
> **Quem fez:** a sessão de estudo, a pedido do aluno. Este guia explica **o que foi feito e por quê**, no formato dos outros dias, para você estudar o PR e conseguir fazer o mesmo sozinho num próximo DTO.

---

## 0. O objetivo em uma tabela

| Rota | Antes | Depois |
|---|---|---|
| `GET /accounts/{id}` | devolvia a `AccountEntity` (a classe do banco) | devolve `AccountResponse` |
| `POST /transactions` | devolvia a `TransactionEntity`, com o `sender` e o `receiver` **inteiros**, inclusive o **saldo** das duas contas | devolve `TransactionResponse`, com só `id` e `ownerName` de cada conta |
| Ordem dos campos no JSON | `ownerName, type, balance, id, createdAt` (a ordem do construtor da entidade) | `id` primeiro, na ordem que **você** escolheu no DTO |

Exemplo do JSON novo de uma transação:

```json
{
  "id": 1,
  "description": "aluguel",
  "amount": 30,
  "type": "EXPENSE",
  "date": "2026-11-30T10:00:00",
  "sender":   { "id": 1, "ownerName": "Ana" },
  "receiver": { "id": 2, "ownerName": "Bia" }
}
```

---

## 1. Por que não devolver a entidade?

Você já tem DTOs de **entrada** (`AccountRequest`, `TransactionRequest`), criados nos dias 22 e 24. O DTO de **resposta** é o outro lado da mesma ideia:

```
JSON que chega ──► Request (DTO) ──► Entity ──► banco
JSON que sai   ◄── Response (DTO) ◄── Entity ◄── banco
```

Quatro motivos para não devolver a entidade direto:

1. **Vazamento de dados.** Antes, quem criava uma transação recebia de volta o **saldo da conta de quem recebeu o dinheiro**. Você viu isso no teste manual do dia 24: `"receiver":{"ownerName":"Bia","balance":80.00,...}`. Não precisava, e não devia.
2. **O banco e a API ficam presos um ao outro.** Se amanhã você renomear a coluna `owner_name` ou trocar `balance` por `balanceInCents`, todo cliente da API quebra. Com o DTO, a entidade muda e o `toResponse()` cuida da tradução: **o contrato da API continua igual**.
3. **Relacionamentos `LAZY`.** `sender` e `receiver` são `@ManyToOne(fetch = LAZY)`: o Hibernate só busca a conta quando alguém pede. Serializar a entidade inteira faz o Jackson "puxar o fio" e disparar consultas extras, ou estourar `LazyInitializationException` quando a sessão do banco já fechou. O DTO pega só o que precisa (`id` e `ownerName`).
4. **Você decide o formato.** Ordem dos campos, nomes, o que aparece e o que não aparece.

> 🧠 **Regra de bolso:** entidade é o formato do **banco**; DTO é o formato do **contrato** com quem usa a API. Os dois podem até ser parecidos hoje, mas cada um muda por motivos diferentes.

---

## 2. Conceitos

### 2.1 Função de extensão (Kotlin)
Em vez de escrever `AccountResponse.from(conta)`, o Kotlin deixa você "ensinar" uma classe nova a fazer algo, **sem mexer nela**:

```kotlin
fun AccountEntity.toResponse() = AccountResponse(
    id = requireNotNull(id) { "Conta sem id: só converta contas que já foram salvas" },
    ownerName = ownerName,
    ...
)
```

Dentro da função, `ownerName` é o `ownerName` **da conta** em que você chamou. O uso fica natural: `accountService.findById(id).toResponse()`.

### 2.2 `requireNotNull`
Na entidade, `id` é `Long?`: antes de salvar, ele é `null`. No DTO, `id` é `Long`: uma resposta **sempre** tem id. O `requireNotNull` faz a ponte. Se alguém tentar converter uma conta que ainda não foi salva, estoura `IllegalArgumentException` com uma mensagem clara, em vez de devolver `"id": null` para o cliente.

### 2.3 DTO aninhado (`AccountSummary`)
A transação precisa dizer **quem** mandou e **quem** recebeu, mas não precisa da conta inteira. Por isso existe um DTO menor, só com `id` e `ownerName`. Esse formato também mantém `$.sender.id` funcionando, então quem já usava esse caminho no JSON não quebra.

---

## 3. Passo a passo do que foi feito

### Passo 1: `AccountResponse`
**Arquivo novo:** `src/main/kotlin/.../Domain/Dto/AccountResponse.kt`

```kotlin
data class AccountResponse(
    val id: Long,
    val ownerName: String,
    val type: AccountType,
    val balance: BigDecimal,
    val createdAt: LocalDateTime,
)

fun AccountEntity.toResponse() = AccountResponse(
    id = requireNotNull(id) { "Conta sem id: só converta contas que já foram salvas" },
    ownerName = ownerName,
    type = type,
    balance = balance,
    createdAt = createdAt,
)
```

### Passo 2: `TransactionResponse` e `AccountSummary`
**Arquivo novo:** `src/main/kotlin/.../Domain/Dto/TransactionResponse.kt`, com a mesma ideia, mais o resumo da conta. A função `AccountEntity.toSummary()` é `private`: só a conversão de transação usa.

### Passo 3: controllers devolvem o DTO
Nos dois controllers, a mudança é sempre a mesma: o **tipo de retorno** troca de `...Entity` para `...Response`, e o resultado do service ganha um `.toResponse()` no final.

```kotlin
// antes
fun findById(@PathVariable id: Long): AccountEntity = accountService.findById(id)
// depois
fun findById(@PathVariable id: Long): AccountResponse = accountService.findById(id).toResponse()

// listas: .map em cada item (dia 3, coleções)
fun findAll(): List<AccountResponse> = accountService.findAll().map { it.toResponse() }
```

> **Os services não mudaram.** Eles continuam trabalhando com entidades (e o cache continua guardando entidades). A conversão acontece **na borda**, no controller, que é quem conversa com o mundo de fora.

### Passo 4: testes

| Teste | O que garante |
|---|---|
| `ResponseMappingTest` (novo, 4 testes) | `toResponse()` copia todos os campos; a transação vira resumo de contas; entidade sem id não vira resposta |
| `AccountControllerTest` (+1) | o JSON da conta tem **exatamente 5** campos |
| `TransactionControllerTest` (+1) | `sender` e `receiver` têm `id` e `ownerName`, e **não** têm `balance` nem `createdAt` |
| `IntegrationTest` (+2 checagens) | com o Spring e o banco H2 de verdade, o `POST /transactions` não devolve o saldo |

Dois testes antigos quebraram e foram ajustados: o mock do service devolvia a **mesma** transação que recebeu, ainda **sem id**. O banco de verdade sempre devolve com id, então o mock agora devolve uma cópia com id (função `salva(...)` no fim do `TransactionControllerTest`).

Resultado: **210 testes, 0 falhas.** Também rodei a API de verdade (MySQL + JWT) numa cópia temporária e conferi o JSON novo com `curl`.

---

## 4. Como verificar

- [ ] `./gradlew test` → **210 testes, 0 falhas**
- [ ] Com a API rodando, repita o 8.8 do `DIA_24_VALIDACAO.md` (transação válida) e confira que o `sender` e o `receiver` só têm `id` e `ownerName`
- [ ] `GET /accounts` mostra o `id` como primeiro campo

---

## 5. Perguntas para pensar

1. Antes desta mudança, o que um usuário mal-intencionado conseguia descobrir só criando transações de R$ 0,01 para outras contas?
2. Por que a conversão para DTO fica no **controller**, e não no **service**?
3. Se você trocar o nome do campo `balance` da entidade para `saldo`, o que muda no JSON da API? E se a troca for no `AccountResponse`?
4. Por que `id` é `Long?` na entidade e `Long` no DTO?
5. O `AccountRequest` e o `AccountResponse` são parecidos. Por que não usar uma classe só para os dois?
6. O `TokenResponse`, no `AuthController`, já era um DTO de resposta antes deste PR. Procure nos controllers: depois desta mudança, sobrou alguma rota que devolve uma entidade?

---

## 6. Achado durante o teste manual (fora do escopo deste estudo)

Ao testar o `PUT /transactions/{id}` (mudar o valor de 30 para 20), os saldos ficaram **errados**: Ana 50 e Bia 100, quando o certo seria Ana 80 e Bia 70. O mesmo acontece com o código da `master`, então **não foi causado por este PR**.

**Causa provável:** o `AccountService.findById` tem `@Cacheable`, e o cache (Caffeine) guarda o **próprio objeto** `AccountEntity`. O `POST /transactions` altera o saldo desse objeto em memória, e no `PUT` o controller pega as contas do cache, com saldos antigos/alterados, e o `transfer` grava esses valores por cima do banco. É exatamente o tema do **item 7 da fila** (cache e concorrência), que ficou anotado no `PROGRESSO.md` com prioridade.
