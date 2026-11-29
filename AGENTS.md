# ServiFarma repo

Two independent apps; no root manifest or shared task runner. `cd` into the relevant app before running commands.

## Layout
- `appServifarmaB/` — Spring Boot 4.1.0 / Java 21 backend (Maven wrapper). Entry point `com.example.proyecto.app.AppServifarmaBApplication`; note the package is `com.example...`, not the `com.rio.proyecto.app` groupId in `pom.xml`.
- `appServifarmaF/` — Angular 21 standalone frontend (`@angular/build:application`), dev server :4200, calls `http://localhost:8080/api`; backend CORS whitelists :4200.
- `BDservifarma.sql` (repo root) — MySQL schema + seed for `servifarmabd`; run manually on a fresh local DB (`CREATE DATABASE` is not idempotent). The backend `.gitignore` ignores `*.sql`/`*.db`, so new DB scripts inside `appServifarmaB/` will not be tracked.
- Frontend routing is centralized in `src/app/app.routes.ts`: most features lazy-load via `loadComponent` under `LayoutComponent` + `AuthGuard`; admin-only routes use `data: { roles: ['admin'] }` and are also enforced by the backend.

## Backend commands (from `appServifarmaB/`)
- `.\mvnw.cmd spring-boot:run` — or use `.vscode/launch.json`, which sets `SPRING_PROFILES_ACTIVE=dev` plus env vars.
- `.\mvnw.cmd test` — self-contained: `src/test/resources/application.properties` fully replaces main config with H2 in-memory (`MODE=MySQL`, `create-drop`) and dummy JWT/mail/Cloudinary values. No MySQL or external service required.
- `.\mvnw.cmd clean package` — build.
- `*IT.java` tests are NOT run by `mvn test`/`mvn verify`: Failsafe exists only in the Spring Boot parent's `pluginManagement` and is not activated in `pom.xml`. Run explicitly, e.g. `.\mvnw.cmd test -Dtest=ClienteRepositoryIT`.

## Frontend commands (from `appServifarmaF/`)
- `npm ci` (npm 11.6.2, lockfile committed), `npm start`, `npm run build`, `npm run watch`.
- `npm test` uses **Vitest** via `@angular/build:unit-test` (jsdom by default), not Karma/Jasmine; `tsconfig.spec.json` declares `vitest/globals`. Focused run: `npx ng test --include=<glob> --watch=false` or `--filter=<regex>`. No `*.spec.ts` files exist yet.
- Production builds replace `environment.ts` with `environment.prod.ts`, whose `apiUrl` is still a placeholder (`TU_DOMINIO_BACKEND_PRODUCCION`) — set it before a real deploy.

## Gotchas
- Spring Boot 4 moved test-slice APIs: use `org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest`; MockMvc/`TestEntityManager` come from `spring-boot-starter-webmvc-test` and `spring-boot-starter-data-jpa-test` (already declared). The old `...boot.test.autoconfigure.orm.jpa...` imports will not compile.
- Lombok 1.18.42 + MapStruct 1.6.0 need the `lombok-mapstruct-binding` annotation processor and the `--add-opens` flags in `.mvn/jvm.config` on newer JDKs; do not remove either. MapStruct uses component model `spring` and `unmappedTargetPolicy=IGNORE`.
- Both MySQL and PostgreSQL JDBC drivers are declared, but runtime is MySQL (`MySQLDialect`, `jdbc:mysql://localhost:3306/servifarmabd`, `ddl-auto=update`, port 8080); Postgres is not the default.
- Secrets (DB password, JWT secret, Cloudinary, SMTP, RENIEC key) have committed defaults in `src/main/resources/application.properties`; override via env vars (see `.env.example` and backend `.vscode/launch.json`), never commit real values.
- Bootstrap CSS/JS and Bootstrap Icons are included globally by `angular.json`; do not re-import them per component.
- TS is strict (`strictTemplates`); Prettier config lives in `package.json` (printWidth 100, single quotes, `angular` parser for HTML), 2-space indent per `.editorconfig`.
- Frontend `.vscode/launch.json` "ng test" still points at Karma's old port 9876 — stale, ignore it.
- Comments, commit messages and user-facing text are in Spanish; match that when adding docs/comments.


## Reglas de negocio y arquitectura (SGIBS)
- Respetar estrictamente las capas: `Controller` -> `Service` / `ServiceImpl` -> `Repository` -> `Entity` (usando MapStruct para DTOs).
- Usar `DuplicadoException` y `ResourceNotFoundException` para errores de negocio[cite: 2]; nunca usar `catch (Exception)` genéricos[cite: 2].
- No hardcodear umbrales de negocio (ej. 6 meses de vencimiento, 90 días de rotación, 7 días de devolución): leerlos siempre desde la tabla `parametros_sistema`[cite: 2].
- Si agregas tablas o columnas nuevas, recuerda actualizar también `BDservifarma.sql` en la raíz (los `.sql` dentro de `appServifarmaB/` están ignorados por Git).