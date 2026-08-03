# NPU Inference Platform Backend

Spring Boot backend for the NPU inference management platform.

The backend keeps the Java package name `com.example.demo` for compatibility with the existing source structure and IDEA configuration.

## Docker Development

There are two Docker Compose modes.

### Development Dependencies

The development compose file is intentionally limited to dependencies:

- MySQL
- Redis

The backend still runs locally from IDEA, and the frontend still runs locally with `npm run dev`.

See [docs/deploy/docker_dev.md](docs/deploy/docker_dev.md) for setup and commands.

```bash
docker compose -f docker-compose.dev.yml --env-file .env up -d
```

### Full Demo

The full compose file starts frontend, backend, MySQL, and Redis for demonstration:

```bash
docker compose -f docker-compose.full.yml --env-file .env up --build -d
```

See [docs/deploy/docker_full.md](docs/deploy/docker_full.md) for details.

NPU board access, model files, ELF binaries, datasets, and vendor conversion tools are not baked into Docker images. They stay external and are configured through environment variables and host directory mounts.
