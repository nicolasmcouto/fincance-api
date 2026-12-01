package tregu_studing_plan.finance_api.Domain.Dto

import org.junit.jupiter.api.Test
import tregu_studing_plan.finance_api.Domain.Enum.AccountType
import tregu_studing_plan.finance_api.Domain.Enum.TransactionType
import tregu_studing_plan.finance_api.support.Fixtures
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

// Testes puros (sem Spring) da conversão entidade -> DTO de resposta.
class ResponseMappingTest {

    private val alice = Fixtures.account(id = 1L, ownerName = "Alice", type = AccountType.SAVINGS, balance = "100.00")
    private val bob = Fixtures.account(id = 2L, ownerName = "Bob", balance = "50.00")

    @Test
    fun `AccountEntity toResponse copia todos os campos`() {
        val response = alice.toResponse()

        assertEquals(
            AccountResponse(
                id = 1L,
                ownerName = "Alice",
                type = AccountType.SAVINGS,
                balance = BigDecimal("100.00"),
                createdAt = Fixtures.FIXED_DATE,
            ),
            response,
        )
    }

    @Test
    fun `conta sem id nao vira resposta`() {
        val naoSalva = Fixtures.account(id = null)

        assertFailsWith<IllegalArgumentException> { naoSalva.toResponse() }
    }

    @Test
    fun `TransactionEntity toResponse resume as contas em id e nome`() {
        val transacao = Fixtures.transaction(alice, bob, id = 10L, description = "Aluguel", amount = "30.00")

        val response = transacao.toResponse()

        assertEquals(10L, response.id)
        assertEquals("Aluguel", response.description)
        assertEquals(BigDecimal("30.00"), response.amount)
        assertEquals(TransactionType.EXPENSE, response.type)
        assertEquals(Fixtures.FIXED_DATE, response.date)
        assertEquals(AccountSummary(id = 1L, ownerName = "Alice"), response.sender)
        assertEquals(AccountSummary(id = 2L, ownerName = "Bob"), response.receiver)
    }

    @Test
    fun `transacao sem id nao vira resposta`() {
        val naoSalva = Fixtures.transaction(alice, bob, id = null)

        assertFailsWith<IllegalArgumentException> { naoSalva.toResponse() }
    }
}
