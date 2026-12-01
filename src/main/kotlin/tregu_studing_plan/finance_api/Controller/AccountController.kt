package tregu_studing_plan.finance_api.Controller

import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import tregu_studing_plan.finance_api.Domain.Dto.AccountRequest
import tregu_studing_plan.finance_api.Domain.Dto.AccountResponse
import tregu_studing_plan.finance_api.Domain.Dto.toResponse
import tregu_studing_plan.finance_api.Domain.Entity.AccountEntity
import tregu_studing_plan.finance_api.Service.AccountService

@RestController
@RequestMapping("/accounts")
class AccountController(
    private val accountService: AccountService,
) {

    @GetMapping
    fun findAll(): List<AccountResponse> = accountService.findAll().map { it.toResponse() }

    @GetMapping("/{id}")
    fun findById(@PathVariable id: Long): AccountResponse = accountService.findById(id).toResponse()

    @PostMapping
    fun create(@Valid @RequestBody request: AccountRequest): ResponseEntity<AccountResponse> {
        val created = accountService.create(
            AccountEntity(
                ownerName = request.ownerName,
                type = request.type,
                balance = request.balance,
            ),
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(created.toResponse())
    }

    @PutMapping("/{id}")
    fun update( @PathVariable id: Long, @Valid @RequestBody request: AccountRequest): AccountResponse =
        accountService.update(
            id,
            AccountEntity(
                ownerName = request.ownerName,
                type = request.type,
                balance = request.balance,
            ),
        ).toResponse()
    @DeleteMapping("/{id}")
    fun delete(@PathVariable id: Long): ResponseEntity<Void> {
        accountService.delete(id)
        return ResponseEntity.noContent().build()
    }
}
