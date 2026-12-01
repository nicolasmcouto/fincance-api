# Item 2 da fila: juntar os testes da `feat/integration-test` (merge e conflitos)

> **Fase 2, ligado ao dia 34 (testes de integração).** Estudo de **git**: merge, conflitos e branches que ficaram para trás.
> **Data:** 30/11/2026 · **Branch:** `estudo/34-merge-testes-integracao`
> **Quem fez:** a sessão de estudo, a pedido do aluno ("realize todos os passos"). Este guia explica **o que foi feito e por quê**, para você estudar o PR com calma e conseguir refazer sozinho numa próxima vez.

---

## 0. O objetivo em uma tabela

| | Antes | Depois |
|---|---|---|
| Testes na `master` | 19 (validação) | **204** |
| `contextLoads()` | removido (exigia MySQL ligado) | de volta, usando **H2** em memória |
| Testes de integração (MockMvc + Spring inteiro + banco) | só na `feat/integration-test` | na branch do estudo, indo para a `master` |
| Cache de transações | usava o nome `"accounts"` (misturava contas e transações) | usa `"transactions"` |
| Teste do refresh token | ninguém conferia se o refresh abre rotas protegidas | 3 testes garantem que **não** abre |

---

## 1. Conceitos

### 1.1 O que é um merge
Duas branches saíram do mesmo ponto e cada uma andou para um lado:

```
                 b3971ca ── 3b30e2b          ← feat/integration-test (186 testes)
                /
26768c7 (PR #1)
                \
                 9777c6d ── ... ── 283e9ee   ← master (pacotes reorganizados, validação, PR #4)
```

O **merge** junta as duas linhas num commit novo, que tem **dois pais**. O git tenta juntar sozinho, arquivo por arquivo. Quando os dois lados mexeram **na mesma região do mesmo arquivo**, ele não sabe qual escolher e para: isso é um **conflito**.

### 1.2 Como um conflito aparece no arquivo
O git escreve os dois lados dentro do arquivo, separados por marcadores:

```
<<<<<<< HEAD
o que está na SUA branch (a master, onde você está)
=======
o que vem da OUTRA branch (feat/integration-test)
>>>>>>> feat/integration-test
```

Resolver = **editar o arquivo** para ficar como deve ser (às vezes um lado, às vezes o outro, às vezes os dois misturados), **apagar os marcadores** e dar `git add` no arquivo.

> 🧠 `ours` = o lado de `HEAD` (onde você está). `theirs` = o lado que está chegando. `git checkout --theirs arquivo` pega o arquivo inteiro do outro lado.

### 1.3 Conflito "escondido": o que o git **não** vê
O git só enxerga **texto**. Ele não sabe que a classe `JwtService` mudou de pacote ou que o `isValid` ganhou um parâmetro. Por isso, um merge sem nenhum conflito pode **não compilar**. A regra é: **depois do merge, compile e rode os testes antes de commitar.** Foi aqui que apareceu a maior parte do trabalho deste estudo.

---

## 2. Passo a passo do que foi feito

### Passo 1: branch nova a partir da `master` atualizada

```bash
git switch master
git pull
git switch -c estudo/34-merge-testes-integracao
```

### Passo 2: começar o merge sem commitar

```bash
git merge --no-ff --no-commit feat/integration-test
```

- `--no-ff`: sempre cria o commit de merge (fica claro no histórico que duas linhas se juntaram).
- `--no-commit`: junta, mas **não** commita. Assim dá para compilar e testar antes.

Resultado: **3 conflitos** e 20 arquivos novos de teste.

### Passo 3: resolver os 3 conflitos

| Arquivo | O que cada lado tinha | Como ficou | Por quê |
|---|---|---|---|
| `build.gradle.kts` | `master`: já tinha o MockK. `feat`: MockK + `spring-boot-starter-test` + **duas** versões do Testcontainers (1.20.1 e 1.19.0) + H2 | só o **H2** foi adicionado | O H2 é o banco em memória dos testes. O Testcontainers só entra no item 8 da fila (e estava duplicado, com duas versões). O `spring-boot-starter-test` já vem pelos outros starters de teste do Spring Boot 4 |
| `AccountController.kt` | `master`: `import jakarta.validation.Valid` + imports de cache sem uso. `feat`: tinha apagado os imports de cache | `Valid` fica, imports de cache saem | O `@Valid` é do dia 24 e precisa ficar. Os imports de cache não eram usados (o bug do `@CacheEvict` com `#transation.account.id` já tinha saído do controller) |
| `FinanceApiApplicationTests.kt` | `master`: classe vazia, sem `contextLoads()`. `feat`: 3 testes com H2 | versão da `feat` (`git checkout --theirs`) | É exatamente o `contextLoads()` com H2 que a fila pedia |

### Passo 4: os conflitos escondidos (compilar!)

```bash
./gradlew compileTestKotlin
```

Deu dezenas de erros `Unresolved reference`. Motivo: no commit **"Organinzing packeds"** (9777c6d), as classes mudaram de pacote, e os testes da `feat` ainda apontavam para os pacotes antigos.

| Classe | Pacote antigo | Pacote novo |
|---|---|---|
| `AuthController`, `LoginRequest` | `Security` | `Controller` |
| `JwtService`, `UserService` | `Security` | `Service` |
| `UserEntity`, `Role` | `Security` | `Domain.Entity` |
| `UserRepository` | `Security` | `Domain.Repository` |
| `RegisterRequest` | `Security` | `Domain.Dto` |
| `AppUserDetailsService` | `Security` | **não existe mais** (virou o `UserService.findByEmail`) |

O que foi feito:
1. **Imports trocados** para os pacotes novos.
2. **Testes movidos** para o pacote da classe que testam (regra: o teste mora no mesmo pacote da classe testada), com `git mv` para o git entender que é o mesmo arquivo:
   - `Security/AuthControllerTest.kt` → `Controller/AuthControllerTest.kt`
   - `Security/JwtServiceTest.kt` → `Service/JwtServiceTest.kt`
   - `Security/UserServiceTest.kt` → `Service/UserServiceTest.kt`
3. **`AppUserDetailsServiceTest.kt` apagado**: ele testava uma classe que não existe mais. O comportamento que importa (achar usuário pelo e-mail) já é coberto pelo `UserServiceTest$FindByEmail`.

### Passo 5: o `isValid` agora recebe `TokenType`

Depois dos pacotes, sobraram 15 erros `No value passed for parameter 'expectedType'`. Em 16/11 você corrigiu o `JwtService` para o token carregar o tipo (`ACCESS` ou `REFRESH`), e o `isValid` passou a ser `isValid(token, expectedType)`. Os testes da `feat` são de antes disso.

- No `AuthControllerTest` (rota `/auth/refresh`): `isValid(token, TokenType.REFRESH)`.
- No `JwtServiceTest`: `ACCESS` nos testes de access token e de validação, `REFRESH` nos de refresh token.
- **Dois testes novos** no `JwtServiceTest$Validacao`, que provam a correção de 16/11:
  - `recusa refresh token usado como access token`
  - `recusa access token usado como refresh token`

### Passo 6: rodar tudo e o teste que "documentava o bug"

```bash
./gradlew test
```

204 testes, **1 falha**: `JwtAuthFilterTest > refresh token tambem autentica, porem sem papel algum`.

Esse teste foi escrito **antes** da correção de 16/11 e descrevia o comportamento antigo (errado): mandar um refresh token no header `Authorization` autenticava o usuário. Depois da correção, o filtro só aceita `ACCESS`, então o teste falhou. **Falhou porque o código melhorou.** O teste foi invertido:

```kotlin
fun `refresh token nao autentica - so access token abre rotas protegidas`() {
    val refresh = jwtService.generateRefreshToken("alice@tregu.dev")
    executar(header = "Bearer $refresh")
    assertNull(autenticacaoAtual, "refresh token serve so para /auth/refresh")
}
```

> 🧠 **Lição:** quando um teste antigo quebra, a pergunta é *"o teste estava certo ou o código estava certo?"*. Às vezes o certo é corrigir o código, às vezes é atualizar o teste. Aqui o teste descrevia um bug.

Também foi atualizado um comentário do `IntegrationTest` que dizia que "não existe Bean Validation" (era verdade antes do dia 24).

Resultado final: **204 testes, 0 falhas.**

### Passo 7: commit do merge, push e PR

```bash
git add .
git commit        # o git já sugere "Merge branch 'feat/integration-test' ..."
git push -u origin estudo/34-merge-testes-integracao
gh pr create --base master
```

---

## 3. O que veio de bônus no merge

- **Cache de transações corrigido** (`TransactionService`): `@Cacheable`, `@CachePut` e `@CacheEvict` usavam o cache `"accounts"`. A transação de id 1 e a conta de id 1 disputavam a mesma "gaveta" do cache! Agora usam `"transactions"`. O `@CacheEvict` sem parâmetros também ganhou `value` e `key`.
- **`AccountControllerCacheWiringTest`**: um teste de regressão que sobe o Spring inteiro e garante que o bug do `@CacheEvict(key = "#transation.account.id")` não volta.

---

## 4. Como verificar

- [ ] `./gradlew test` → **204 testes, 0 falhas** (ou botão direito em `src/test/kotlin` → Run, no IntelliJ)
- [ ] **Não precisa de MySQL** para rodar os testes: todos os que sobem o Spring usam H2 em memória
- [ ] `FinanceApiApplicationTests > contextLoads()` verde
- [ ] `git log --graph --oneline -5` mostra o commit de merge com dois pais

---

## 5. Perguntas para pensar

1. O merge teve só 3 conflitos, mas dezenas de erros de compilação. Por que o git não avisou desses erros?
2. Por que usar `--no-commit` no merge, em vez de deixar o git commitar direto?
3. Por que mover os testes de pacote com `git mv`, e não apagar e criar de novo?
4. O teste `refresh token tambem autentica` estava "certo" quando foi escrito? Como você decidiu se corrigia o teste ou o código?
5. Os testes usam H2 com `MODE=MySQL` e o Flyway desligado. O que isso **não** testa? (Dica: é o motivo do item 8 da fila, Testcontainers.)
6. A `feat/integration-test` ficou parada 2 semanas enquanto a `master` andava. O que dá para fazer para os merges não ficarem tão grandes?

---

## 6. Pendências que este estudo deixou

- `src/test/resources/application-test.yaml` usa `MODE=PostgreSQL`, mas os testes sobrescrevem com `MODE=MySQL` nas `properties`. Dá para limpar (ou apagar o arquivo) num estudo futuro.
- Quando o PR for mergeado, a branch `feat/integration-test` pode ser apagada (local e no GitHub).
