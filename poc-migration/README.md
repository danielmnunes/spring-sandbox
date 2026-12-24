# POC Migration: Flyway vs Liquibase

Oitavo laboratório do Spring Sandbox: duas apps Spring Boot **4.1.0** / Java **25** espelhadas para comparar migrations.

| | `pocflyway` | `pocliquibase` |
|---|---|---|
| Formato | SQL versionado (`V1__…sql`) | YAML declarativo (changesets) |
| Tracking | `flyway_schema_history` | `databasechangelog` / `databasechangeloglock` |
| Starter Boot 4.1 | `spring-boot-starter-flyway` (+ `flyway-database-postgresql`) | `spring-boot-starter-liquibase` |
| Schema | `department` → `employee` (FK) → view `v_employee_department` + seed | Igual |

Acesso a dados: JDBC (`JdbcClient`), sem JPA. Endpoint `GET /employees` lê da view em ambas.

Stack comum: Gradle Wrapper **9.7.1**, PostgreSQL **17.10** (Compose local + Testcontainers nos testes), Spotless `googleJavaFormat`, JaCoCo **100%** line + branch.

## Estrutura

```text
pocflyway/
  src/main/resources/db/migration/
    V1__create_department.sql
    V2__create_employee.sql
    V3__create_v_employee_department.sql
    V4__seed_data.sql
  compose.yaml               # postgres:17.10, db pocflyway, porta 5432
pocliquibase/
  src/main/resources/db/changelog/
    db.changelog-master.yaml # inclui 001..004
    changes/001-create-department.yaml
    changes/002-create-employee.yaml
    changes/003-create-v-employee-department.yaml
    changes/004-seed-data.yaml
  compose.yaml               # postgres:17.10, db pocliquibase, porta 5433
```

Seed em ambas: `Engineering` + `People`, employees `Ada Lovelace`, `Grace Hopper` (`Engineering`) e `Alan Turing` (`People`).

Código espelhado: `domain/{Employee,Department,EmployeeDepartmentRow}`, `repository/EmployeeRepository` (`findAll()` via view, `findAllWithDepartmentJoin()` via join), `web/EmployeeController` (`GET /employees`).

## Pré-requisitos

- Java 25 (toolchain resolvida pelo Gradle; CI usa Temurin 25)
- Docker (Compose local + Testcontainers nos testes)

## Subir o Postgres e a app

```bash
# Flyway — postgres na 5432
cd pocflyway
docker compose up -d
./gradlew bootRun

# Liquibase — postgres na 5433
cd pocliquibase
docker compose up -d
./gradlew bootRun
```

O DataSource vem do `spring-boot-docker-compose` (sem URL hardcoded no perfil default). As duas apps sobem por padrão na porta `8080` — rode uma por vez ou sobrescreva com `SERVER_PORT` / `--server.port`.

Verificação rápida:

```bash
curl localhost:8080/employees
```

## Testes, Spotless e cobertura

```bash
cd pocflyway && ./gradlew check
cd ../pocliquibase && ./gradlew check
# opcional: ./gradlew spotlessApply check  (aplica formatação antes)
```

- `check` depende de `spotlessCheck` + `jacocoTestCoverageVerification`
- JaCoCo exige **100%** line + branch
- Testes usam Testcontainers PostgreSQL (`postgres:17.10`) + `@ServiceConnection` via `TestcontainersConfiguration`
- Cobertura por app: `MigrationIT` (tabelas/FK/view), `EmployeeRepositoryIT`, `EmployeeControllerIT` (`GET /employees` retorna os 3 seeds), `DomainRecordsTest`

A CI do repositório (`.github/workflows/ci.yml`) inclui `[poc-migration/pocflyway, poc-migration/pocliquibase]` na matriz de `./gradlew check --no-daemon`, em `push` na `main` e `pull_request`.
