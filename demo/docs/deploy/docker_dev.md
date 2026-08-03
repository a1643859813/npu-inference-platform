# Docker Development Environment

## Scope

This Docker setup is for local development dependencies only. It starts MySQL and Redis with Docker Compose, while the Spring Boot backend should still run from IDEA and the React frontend should still run with `npm run dev`.

The NPU board, model conversion tools, model files, ELF binaries, PTH/ONNX/HXNN artifacts, datasets, and runtime assets are not containerized in this first version.

## Start

Create a local `.env` from `.env.example`, then set local passwords:

```bash
cp .env.example .env
```

Start dependencies:

```bash
docker compose -f docker-compose.dev.yml --env-file .env up -d
```

## Stop

```bash
docker compose -f docker-compose.dev.yml down
```

## Logs

```bash
docker compose -f docker-compose.dev.yml logs -f mysql
docker compose -f docker-compose.dev.yml logs -f redis
```

## Backend Configuration

For local IDEA development, keep MySQL and Redis on localhost:

- MySQL host: `localhost`
- MySQL port: `3306`
- Redis host: `localhost`
- Redis port: `6379`

The current backend configuration uses the database name `springboot_demo`, so `MYSQL_DATABASE` in `.env.example` is set to `springboot_demo`.

Redis in `docker-compose.dev.yml` runs without a password because the current backend Redis configuration does not set one. `REDIS_PASSWORD` is reserved in `.env.example` for a later secured profile.

## SQL Initialization

Docker can auto-run SQL scripts only during the first initialization of an empty MySQL data volume.

The compose file contains a commented optional mount:

```yaml
# - ./docs/sql/init_schema.sql:/docker-entrypoint-initdb.d/init_schema.sql:ro
```

Enable it only after creating `docs/sql/init_schema.sql`. If automatic initialization is not used, execute the SQL files in `docs/sql/` manually against the `springboot_demo` database.

## NPU Notes

The NPU board does not run inside Docker. The backend still connects to the external NPU board through SSH/SFTP.

Do not commit or bake these files into Docker images:

- model files
- ELF runtime programs
- PTH/ONNX/HXNN artifacts
- datasets
- NPU runtime assets
- local conversion toolchains

Configure those paths locally through Spring configuration or external mounted files.

## Future Containerization

`Dockerfile.backend` is a draft for running a prebuilt backend jar. It is not wired into `docker-compose.dev.yml` yet.

The React frontend remains a local Vite development app for now. A production Dockerfile can later build `dist` with Node and serve it with nginx.
