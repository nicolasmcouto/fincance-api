package tregu_studing_plan.finance_api.Domain.Dto

import tregu_studing_plan.finance_api.Domain.Entity.AccountEntity
import tregu_studing_plan.finance_api.Domain.Enum.AccountType
import java.math.BigDecimal
import java.time.LocalDateTime

// O que a API devolve sobre uma conta. É separado da AccountEntity de propósito:
// a entidade é o formato do BANCO, este DTO é o formato do CONTRATO com o cliente.
data class AccountResponse(
    val id: Long,
    val ownerName: String,
    val type: AccountType,
    val balance: BigDecimal,
    val createdAt: LocalDateTime,
)

// Função de extensão: "ensina" a AccountEntity a se transformar em AccountResponse.
// Uso: accountService.findById(id).toResponse()
fun AccountEntity.toResponse() = AccountResponse(
    id = requireNotNull(id) { "Conta sem id: só converta contas que já foram salvas" },
    ownerName = ownerName,
    type = type,
    balance = balance,
    createdAt = createdAt,
)
