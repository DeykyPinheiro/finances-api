# Arquitetura e Políticas de Engenharia — `finances-api`

## 1. Monólito Modular e Bounded Contexts

A aplicação segue um **Monólito Modular** com **Clean Architecture** e **DDD** dentro de `com.finances`, validado automaticamente pelo [ArchitectureTest.java](../src/test/java/com/finances/ArchitectureTest.java):

| Módulo | Responsabilidade | Candidato a microsserviço |
| --- | --- | --- |
| `user` | Cadastro, consulta, atualização e remoção de usuários; exposição de credenciais via `user.api.UserCredentialsPort` | Sim |
| `auth` | Autenticação, emissão e validação de tokens JWT, publicação de JWKS | Sim |
| `account` | Gestão de contas bancárias (referencia apenas `ownerId`) | Sim |
| `transaction` | Lançamentos financeiros e valor monetário (referencia apenas `accountId`) | Sim |
| `shared` | Contratos transversais sem regra de negócio (`BusinessException`, `EntityNotFoundException`, `PageQuery`, `PageResult`) e suporte web global | Não (biblioteca/kernel) |
| `bootstrap` | Composição Spring Security (`ResourceServerConfig`, `SecurityFilter`) e endpoint `/hello` | Não (camada de inicialização) |
| `treasury` | Classificação de caixa, bancos e cartões, posição de liquidez, conciliação manual e projeção de caixa | Possível |

## 2. Mapa de Dependências

```mermaid
flowchart LR
    bootstrap --> auth_api["auth.api"]
    bootstrap --> user_api["user.api"]
    auth --> user_api
    user --> shared_api["shared.api"]
    auth --> shared_api
    account --> shared_api
    transaction --> shared_api
    shared_infra["shared.infrastructure"] --> shared_api
```

## 3. Regras de Comunicação entre Módulos

1. **Somente pela API pública:** um módulo nunca acessa `domain`, `application` ou `infrastructure` de outro módulo — apenas `com.finances.<modulo>.api`.
2. **Sem dependências circulares:** validado por `semCiclosEntreModulos` no ArchUnit.
3. **Sem compartilhamento de entidades internas ou tabelas:** `account` armazena `ownerId` (`Long`) e `transaction` armazena `accountId` (`Long`).
4. **Camadas internas:**
   - `api`: contratos públicos (interfaces, DTOs imutáveis e exceções). Não depende de `domain`, `application` ou `infrastructure`.
   - `domain`: Java puro (entidades, value objects, invariantes e ports). Não depende de Spring, JPA ou Jackson.
   - `application`: casos de uso orquestrando `domain` e contratos `.api`. Não depende de `infrastructure`.
   - `infrastructure`: controllers REST, adapters JPA, segurança e configuração Spring.

## 4. Políticas de Tamanho e Complexidade

Automatizadas via Maven (`verify`):

| Métrica | Alvo | Bloqueio no build | Ferramenta |
| --- | --- | --- | --- |
| Método | Até 30 linhas | Acima de 50 linhas | Checkstyle (`MethodLength`) + PMD (`NcssCount`) |
| Classe | Até 200 linhas | Acima de 300 NCSS | PMD (`NcssCount`, `GodClass`) |
| Arquivo | Até 300 linhas | Acima de 500 linhas | Checkstyle (`FileLength`) |
| Parâmetros por método | Até 5 | Acima de 7 | Checkstyle (`ParameterNumber`) + PMD (`ExcessiveParameterList`) |
| Campos por classe | Até 12 | Acima de 12 | PMD (`TooManyFields`) |
| Aninhamento `if` / `for` | Até 2 níveis | Acima de 2 níveis | Checkstyle (`NestedIfDepth`, `NestedForDepth`) + PMD (`AvoidDeeplyNestedIfStmts`) |
| Complexidade Ciclomática (CCN) | 1–10 aceitar; 11–15 revisar; 16–20 refatorar | Acima de 20 | Checkstyle (`CyclomaticComplexity`) + PMD (`CyclomaticComplexity`) |
| Complexidade Cognitiva | Até 14 | Acima de 14 | PMD (`CognitiveComplexity`) |
| Duplicação de código | Zero blocos duplicados | Falha no `cpd-check` | PMD CPD |
| Cobertura de testes | ≥ 80% linhas e branches | Falha no `jacoco:check` | JaCoCo |
| Mutation testing | ≥ 80% | Falha no profile `pitest` | PIT |

## 5. Exceções e Justificativas

Qualquer supressão exige justificativa explícita no código ou filtro versionado:
- **Checkstyle:** `// CHECKSTYLE.OFF: <Regra> - <justificativa>` ... `// CHECKSTYLE.ON: <Regra>`.
- **PMD:** `@SuppressWarnings("PMD.<Regra>")` acompanhado de comentário explicando o motivo.
- **SpotBugs:** filtro versionado em `config/spotbugs-exclude.xml` com comentário do motivo técnico.

## 6. Tesouraria e conciliação

- O módulo `treasury` mantém sua classificação operacional em schema próprio. As contas e os saldos contábeis continuam como fonte dos lançamentos.
- Caixa e bancos são contas patrimoniais de ativo e compõem o saldo disponível. Cartões são contas de passivo e aparecem na posição, mas não são somados à liquidez.
- A conciliação manual guarda a fotografia do saldo externo, o saldo reconstruído do razão e a diferença. Itens registram correspondência, ausência, duplicidade e divergência sem editar lançamentos.
- O fluxo realizado usa movimentos de caixa e bancos. O projetado acrescenta obrigações abertas com vencimento no período e fica separado do saldo disponível.
- Valores em moedas distintas não são agregados. Importação CSV/OFX permanece posterior.
