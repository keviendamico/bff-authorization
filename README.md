# bff-authorization

Internal authentication/authorization service: it validates Keycloak tokens, auto-provisions users on first login, synchronizes roles, and signs the **internal JWT** (RS256) used by the rest of the system. It is a classic Spring MVC service (not reactive) and is reachable only from `bff-gateway` — never directly from the browser.

## Purpose

This service is the system's trust anchor: it is the only place that decides who a user is and which roles they hold internally. It never talks to the browser and never runs the OAuth2 login flow itself — it only ever sees a Keycloak access token that `bff-gateway` has already obtained and validated.

The system is made of two cooperating services:

- **`bff-gateway`** (separate repo) — the single entry point from the browser, runs the Authorization Code Flow (PKCE) against Keycloak, keeps the user session in Redis, and forwards authenticated requests here.
- **`bff-authorization`** (this repo) — receives a Keycloak access token from the gateway and exchanges it for an internal JWT (RS256), also handling user auto-provisioning and role sync. It is never reachable directly from the browser: only the gateway can call it.

No other microservices exist in the current scope of the project.

### Flow overview

1. `bff-gateway` sends a valid Keycloak access token to `POST /auth/token`. This is the **only** entry point for authentication: it is called both at login and whenever the gateway transparently refreshes the Keycloak token — this service treats both cases identically.
2. On the first call for a given user, the user is auto-provisioned (idempotent UPSERT on `keycloak_sub`).
3. On every call, the user's roles are synchronized against Keycloak's current realm roles (new ones added, revoked ones removed). Keycloak roles with no internal match are ignored (logged as a warning).
4. An internal JWT (RS256) is signed and returned, containing only `sub`, `keycloak_sub`, `preferred_username`, `roles[]`, `iat`, `exp` — no PII.
5. Downstream consumers can query a user's roles via `GET /auth/users/{id}/roles`, authenticated with the internal JWT (self or `ADMIN`).

## Tech stack

| Aspect | Value |
|---|---|
| Language | Java 25 |
| Framework | Spring Boot 4.0.6, Spring MVC (not WebFlux — a classic stateless service behind a reactive gateway) |
| Persistence | PostgreSQL + Spring Data JPA, schema managed by Flyway |
| Authentication | Spring Security OAuth2 Resource Server for the internal JWT; the Keycloak token on the exchange route is validated in the service layer, not by the security filter |
| Secrets/keys | Local files (`dev-keys/*.pem`) or environment variables — no external secret manager |

## Project structure

```
bff-authorization/
├── docker-compose-local.yml      ← local infra: Postgres only (Keycloak lives in bff-gateway's compose)
├── dev-keys/                     ← dev RS256 keypair (gitignored)
└── src/main/java/it/kevien/bff/authorization/
    ├── config/                  ← SecurityConfig, JwtKeyConfig, JwtSigner
    ├── domain/entity/           ← UserEntity, RoleEntity, UserRoleEntity, UserRoleId
    ├── domain/repository/       ← UserRepository, RoleRepository, UserRoleRepository
    ├── service/                 ← TokenService
    ├── api/                     ← AuthController
    ├── api/dto/                 ← TokenResponse, RoleDto
    └── exception/               ← ErrorCode, GlobalExceptionHandler and friends
```

## Exposed endpoints

| Method | Path | Auth | Note |
|--------|------|------|------|
| `POST` | `/auth/token` | Bearer Keycloak token | Only called by the gateway. Same contract for login and transparent refresh |
| `GET` | `/auth/users/{id}/roles` | Bearer internal JWT (`ADMIN` or self) | |
| `GET` | `/actuator/health` | None | |

`POST /auth/token` response:

```json
{ "internalJwt": "eyJ...", "expiresAt": "2026-07-18T10:15:00Z", "provisioned": true }
```

`provisioned: true` only if this call just created the user (first login).

| Status | Code |
|--------|------|
| `401` | `INVALID_KEYCLOAK_TOKEN` |
| `403` | `NO_VALID_ROLE` |
| `403` | `USER_DISABLED` |
| `409` | `CONCURRENT_UPDATE` |

## Running locally

Precondition: Keycloak must already be reachable on `localhost:8180` — it is started from `bff-gateway`'s compose, not from this repo. Start that repo first (at least the Docker infra + realm setup), then:

### 1. This repo's infrastructure

```bash
docker compose -f docker-compose-local.yml up -d   # Postgres
```

### 2. RS256 dev key pair

The internal JWT is signed here with an RSA **private** key and verified in `bff-gateway` with the matching **public** key. The pair is generated once and shared between the two repos — the private key stays only here, the gateway only ever gets the public half.

If the pair doesn't exist yet:

```bash
mkdir -p dev-keys
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out dev-keys/jwt_private_dev.pem
openssl rsa -pubout -in dev-keys/jwt_private_dev.pem -out dev-keys/jwt_public_dev.pem
```

- Keep both files here (`jwt.signing-key-path` and `jwt.public-key-path` point to them).
- Copy `dev-keys/jwt_public_dev.pem` into `bff-gateway/dev-keys/jwt_public_dev.pem` — never copy the private key anywhere else.
- Both files are gitignored: never commit them.

### 3. Local configuration for this repo

Create `src/main/resources/application-dev.yml` (gitignored, not committed):

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/bff_authorization
    username: bff
    password: changeit

jwt:
  public-key-path: dev-keys/jwt_public_dev.pem
  signing-key-path: dev-keys/jwt_private_dev.pem

keycloak:
  jwk-set-uri: http://localhost:8180/realms/bff/protocol/openid-connect/certs
```

### 4. Start the service

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

At startup, Flyway creates the schema and seeds the default roles (`ADMIN`, `USER`); Hibernate only validates the mapping (`ddl-auto: validate`) — the schema stays entirely owned by Flyway.

### End-to-end verification

1. Log in from `bff-gateway` (`http://localhost:8080/login`).
2. Check that a row was created in the `users` table for the logged-in user, and that `user_roles` matches their Keycloak realm roles.
3. Log in again with the same user — no duplicate row should be created, `provisioned` should be `false` on the response the gateway receives.
4. `GET /auth/users/{id}/roles` with the internal JWT should return `200` for `ADMIN` or the user themself, `403` otherwise.