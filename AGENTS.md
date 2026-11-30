# ServiFarma repo

Two independent apps, no root manifest, no CI, no shared task runner. `cd` into the app before running anything.

## Layout
- `appServifarmaB/` — Spring Boot 4.1.0 / Java 21, Maven wrapper. Package is `com.example.proyecto.app` (entry point `AppServifarmaBApplication`), which does NOT match the `com.rio.proyecto.app` groupId in `pom.xml`. Layers: `controller` → `service`/`ServiceImpl` → `repository` → `entity`, with `mapper` (MapStruct), `dto`, `exception`, `security`, `auth`, `scheduler`, `config`.
- `appServifarmaF/` — Angular 21 standalone (`@angular/build:application`), dev server :4200, API at `http://localhost:8080/api`. Code split into `src/app/core/` (`layout/`, `models/`, `services/`, `auth.ts`, `auth-guard.ts`, `token-interceptor.ts`) and `src/app/features/<domain>/`.
- `BDservifarma.sql` (repo root) — MySQL schema + seed + appended incremental scripts (RF31/RF32/RF34…). One-shot on a fresh DB (`CREATE DATABASE servifarmaBD` and `CREATE TABLE` are not idempotent; later inserts use `WHERE NOT EXISTS`). The JDBC URL uses `servifarmabd` (case differs — only an issue on case-sensitive filesystems). Backend `.gitignore` ignores `*.sql`/`*.db`, so DB scripts inside `appServifarmaB/` are never tracked: keep them at the repo root.
- Dev DB relies on `ddl-auto=update`, so schema drifts automatically; update `BDservifarma.sql` by hand for fresh installs.

## Commands — backend (from `appServifarmaB/`)
- `.\mvnw.cmd spring-boot:run` / `.\mvnw.cmd clean package`. Wrapper is `distributionType=only-script` (Maven 3.9.16, no `maven-wrapper.jar`); no global `mvn` installed. Also runnable via `.vscode/launch.json` (untracked/gitignored), which injects env vars and `SPRING_PROFILES_ACTIVE=dev`.
- `SPRING_PROFILES_ACTIVE=dev` is a **no-op**: no `application-dev.properties` and no `@Profile` beans exist. Config = `application.properties` defaults + env vars (see `.env.example`).
- **There is no `src/test` directory** (all tests were deleted in commit `c186f392`); `mvn test` runs 0 tests. Test deps are still declared (H2, `spring-boot-starter-test`, `...-webmvc-test`, `...-data-jpa-test`). To restore the old H2 test config: `git show c186f392^:appServifarmaB/src/test/resources/application.properties`.
- Failsafe is not configured (only parent `pluginManagement`), so `*IT.java` never runs under `test`/`verify` — run explicitly: `.\mvnw.cmd test -Dtest=SomeIT`.
- Verify with `.\mvnw.cmd clean package`.

## Commands — frontend (from `appServifarmaF/`)
- `npm ci` (lockfile committed, `packageManager: npm@11.6.2`), `npm start`, `npm run build`, `npm run watch`.
- `npm test` = `ng test` → builder `@angular/build:unit-test`, **Vitest** runner + jsdom (no browser), `tsconfig.spec.json` declares `vitest/globals`. Zero `*.spec.ts` files exist yet. Focused runs: `npx ng test --include=<glob> --watch=false`, `npx ng test --filter=<regex>`, dry check `npx ng test --list-tests`.
- No lint/format/typecheck script and no eslint/prettier dependency installed. Prettier config lives in `package.json` (printWidth 100, single quotes, `angular` parser for HTML), 2-space indent per `.editorconfig`. `ng build` does the type checking (`strictTemplates` is on).
- Production builds swap `environment.ts` → `environment.prod.ts`, whose `apiUrl` is still the placeholder `https://TU_DOMINIO_BACKEND_PRODUCCION/api` — set it before deploying.

## Backend gotchas
- Spring Boot 4 moved test-slice APIs: `org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest`, `@WebMvcTest`/MockMvc from `spring-boot-starter-webmvc-test`, `TestEntityManager` from `spring-boot-starter-data-jpa-test`. Old `...boot.test.autoconfigure.orm.jpa...` imports do not compile.
- Lombok 1.18.42 + MapStruct 1.6.0 require the `lombok-mapstruct-binding` entry in `annotationProcessorPaths` and the `--add-opens` flags in `.mvn/jvm.config` — do not remove either (they fix JDK 24/25 crashes). MapStruct: component model `spring`, `unmappedTargetPolicy=IGNORE`.
- Runtime is MySQL only (`MySQLDialect`, `jdbc:mysql://localhost:3306/servifarmabd`, `ddl-auto=update`, port 8080).
- Secrets (DB password, JWT, Cloudinary, SMTP, RENIEC/jsonpe key) have committed defaults in `src/main/resources/application.properties`; override via env vars (`.env.example`, launch.json). Never commit real values.
- Swagger UI is open (`/swagger-ui.html`, `/v3/api-docs/**` are `permitAll`); CORS is centralized in `config/CorsConfig` only (`WebConfig` no longer defines CORS), origin `http://localhost:4200` by default.
- Business errors: throw `DuplicadoException`, `ResourceNotFoundException` or the other `exception/*Exception` types handled by `GlobalExceptionHandler`; don't add generic `catch (Exception)` in services.
- Business thresholds (return window `dias_limite_devolucion`, retention years, etc.) live in the `parametros_sistema` table — read them via `ParametroSistemaService`, never hardcode.
- Schedulers in `config/` (`ScheduledTasks`, `TurnoScheduler`, `SesionScheduler`, `AuditoriaRetentionScheduler`) fire on every local run.

## Frontend gotchas
- Bootstrap CSS/JS and Bootstrap Icons are injected globally in `angular.json`; don't re-import them per component.
- Routing is centralized in `src/app/app.routes.ts`: `LayoutComponent` + `AuthGuard` at the root, features lazy-load via `loadComponent`; admin routes declare `data: { roles: ['admin'] }` (compared lowercased against `authService.getRol()`) and the backend enforces the same roles.
- HTTP goes through the class-based `TokenInterceptor` registered in `app.config.ts` via `provideHttpClient(withInterceptorsFromDi())` + `HTTP_INTERCEPTORS` — new interceptors must be added there. The token is read from `AuthService` (sessionStorage, per-tab), not localStorage.
- `.vscode/launch.json` "ng test" still points at Karma's old port 9876 — stale, ignore it.
- Comments, commit messages and user-facing text are in Spanish; match that when adding docs/comments.
