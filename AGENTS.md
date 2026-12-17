# AGENTS.md

Two independent apps at repo root. Run each from its own directory.

## Layout
- `appServifarmaB/` — Spring Boot 4.1 / Java 21 REST API (`/api`, port 8080), JWT auth.
- `appServifarmaF/` — Angular 21 standalone frontend (port 4200); API base URL in `src/environments/environment.ts`.
- `BDservifarma.sql` — full MySQL schema/bootstrap (already includes `system_configurations`); import before first backend run. `system_configurations.sql` is an idempotent standalone copy.
- `initial.txt`, `log.txt`, `gitlog.txt` — stale commit notes, not documentation.

## Commands
Backend (workdir `appServifarmaB`):
- Run: `.\mvnw.cmd spring-boot:run`
- Test: `.\mvnw.cmd test`
- Single test: `.\mvnw.cmd -Dtest=OrdenCompraServiceImplRf31Test test`
- Only two Mockito unit tests exist (in `src/test/.../unit/service`). No lint/format plugin.

Frontend (workdir `appServifarmaF`):
- Install: `npm install`
- Dev server: `npm start` (Angular CLI, `http://localhost:4200`)
- Build: `npm run build` (production config by default; outputs to `dist/`)
- Test: `npm test` (Vitest); there are currently no `*.spec.ts` files.
- No lint script or ESLint config exists; do not invent `npm run lint`.

## Gotchas
- DB defaults: MySQL `servifarmabd`, user `root` / `rio2005` from `application.properties`; `ddl-auto=update`. `.env` is **not** auto-loaded — set env vars or use `appServifarmaB/.vscode/launch.json` (injects DB/JWT/Cloudinary/SMTP). `.env.example` is documentation only.
- Spring Boot 4: MVC/JPA test support comes from `spring-boot-starter-webmvc-test` and `spring-boot-starter-data-jpa-test`; don't use older Boot 3 test patterns.
- Security authorities use the `ROLE_` prefix. Keep `hasRole('ADMIN')` / `@PreAuthorize("hasRole('ADMIN')")`, not `hasAuthority`.
- Frontend auth deliberately uses `sessionStorage` for per-tab isolation (`src/app/core/auth.ts`); do not switch back to `localStorage`.
- `appServifarmaB/com/**/mapper/*Impl.java` are tracked, IDE-generated MapStruct outputs outside `src`. Maven regenerates them under `target/generated-sources`; edit mapper interfaces, never the `*Impl.java` files.
- MapStruct is Spring-configured (`componentModel=spring`, `unmappedTargetPolicy=IGNORE`) and needs Lombok binding; keep annotation-processor order: Lombok, MapStruct, `lombok-mapstruct-binding`.
- Angular files omit the `.component` suffix (`login.ts`, class `LoginComponent`); components are standalone and routes live in `src/app/app.routes.ts` (lazy `loadComponent`). The `*-module.ts` files under `features/auth` and `features/dashboard` are unused — don't wire new routes there.
- Backend API is under `/api`; only `/api/auth/**`, Swagger, and `/uploads/**` are public (`SecurityConfig`), everything else needs `Authorization: Bearer <jwt>`.
- `environment.prod.ts` has a placeholder `apiUrl` (`https://TU_DOMINIO_BACKEND_PRODUCCION/api`); set it before any production build.
