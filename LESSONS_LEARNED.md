# LESSONS LEARNED — Movie Website

Add non-obvious implementation bugs and their verified fixes here. Do not add generic advice.

- **2026-12-07 — Testcontainers `BadRequestException (Status 400)` on Docker Engine 29+ (`DOCKER_API_VERSION` mismatch):** Docker Desktop `29.2.0` rejects legacy Docker Engine API calls (such as `v1.32` sent by `docker-java` 3.4.2 inside Testcontainers `1.21.0`) with HTTP `400`, causing `DockerClientProviderStrategy` to fail even when Docker Desktop is running. Setting `api.version=1.44` in `backend/src/test/resources/docker-java.properties` fixes `FlywayMigrationIT` and `AuthAndSessionIT` under `./backend/mvnw -f backend/pom.xml verify` without altering global user Docker settings.
