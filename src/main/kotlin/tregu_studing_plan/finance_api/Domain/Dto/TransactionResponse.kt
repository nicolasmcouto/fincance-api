package tregu_studing_plan.finance_api.Domain.Dto

import tregu_studing_plan.finance_api.Domain.Entity.AccountEntity
import tregu_studing_plan.finance_api.Domain.Entity.TransactionEntity
import tregu_studing_plan.finance_api.Domain.Enum.TransactionType
import java.math.BigDecimal
import java.time.LocalDateTime

// O que a API devolve sobre uma transação.
data class TransactionResponse(
    val id: Long,
    val description: String,
    val amount: BigDecimal,
    val type: TransactionType,
    val date: LocalDateTime,
    val sender: AccountSummary,
    val receiver: AccountSummary,
)

// Resumo de uma conta dentro de uma transação: só o necessário para saber "quem".
// Antes, a transação devolvia a conta inteira, inclusive o SALDO de quem recebeu.
data class AccountSummary(
    val id: Long,
    val ownerName: String,
)

fun TransactionEntity.toResponse() = TransactionResponse(
    id = requireNotNull(id) { "Transação sem id: só converta transações que já foram salvas" },
    description = description,
    amount = amount,
    type = type,
    date = date,
    sender = sender.toSummary(),
    receiver = receiver.toSummary(),
)

private fun AccountEntity.toSummary() = AccountSummary(
    id = requireNotNull(id) { "Conta sem id" },
    ownerName = ownerName,
)
