## Local Setup: Postgres Database

The backend expects a Postgres instance, which runs in a Docker container.

0. **Switch to backend folder**

```bash
cd setora-backend
```

1. **Copy the environment file** and edit if necessary:

```bash
cp .env.example .env
```

The `.env` file should contain:

```properties
POSTGRES_DB=setoradb
POSTGRES_USER=setora
POSTGRES_PASSWORD=change-me
POSTGRES_PORT=5432
```

Both Docker Compose and Spring Boot read this file, so there is no need to export the variables manually.

2. **Start the Postgres container**:

```bash
docker compose up -d
```

Confirm it's healthy before continuing:

```bash
docker ps
```

`setora-db` should show `(healthy)` in the `STATUS` column after a few seconds.

3. **Run the backend against it:**

```bash
./gradlew bootRun
```

4. **Stop the database and wipe the data volume** when you're done:

```bash
docker compose down -v
```

Use `docker compose down` (without `-v`) to stop the container but keep the data.

**NOTES:**

- If you change `POSTGRES_USER` or `POSTGRES_PASSWORD` after the container was first created, run `docker compose down -v` first. Postgres only reads these values when it creates a new volume, so otherwise it keeps the old credentials and you get `password authentication failed`.
- Tests do **not** require the container to be running — `application-test.yaml` uses an in-memory H2 database in Postgres-compatibility mode.
- If `docker compose up -d` fails or `docker ps` never shows `(healthy)`, make sure Docker Desktop is actually running first.
- **Close any Postgres server already running on your local computer** before starting the container. A local Postgres usually occupies port `5432`, so the backend would connect to it instead of the container and fail with `password authentication failed for user "setora"`. To stop it on Windows, open `services.msc`, find the PostgreSQL service and stop it.