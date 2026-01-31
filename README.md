# Virtual Secretary - AI-Powered Voice Assistant

Virtual Secretary is an intelligent, multi-tenant voice assistant system built with Spring Boot 3.4 and Java 25, designed to handle phone calls, manage appointments, and provide automated customer service.

## Architecture

This project follows a **Modular Monolith** pattern:

- **api-gateway**: Main runnable application (Spring Boot application)
- **domain-core**: Shared domain primitives and DDD building blocks
- **tenant**: Multi-tenancy management
- **telephony**: Twilio integration and call handling
- **conversation**: LLM orchestration and conversation state machine
- **booking**: Appointment management
- **knowledge**: FAQ and semantic search (RAG)
- **integration**: External integrations (Calendar, webhooks)

## Technology Stack

- **Java 21** (LTS) with modern language features
- **Spring Boot 3.4.2** (preparing for Spring Boot 4)
- **Spring Cloud 2024.0.0** for gateway patterns
- **PostgreSQL 16** with pgvector extension
- **Redis 7** for caching and session management
- **Gradle 9.2** with multi-module setup
- **Flyway** for database migrations

## Prerequisites

- Java 21 (JDK 21)
- Docker and Docker Compose
- Gradle 8.5+ (wrapper included)

## Quick Start

### 1. Clone and setup

```bash
git clone <repository-url>
cd virtual-secretary
cp .env.example .env
```

### 2. Start infrastructure

```bash
docker-compose up -d
```

This starts:
- PostgreSQL on port 5432
- Redis on port 6379
- Adminer (database UI) on port 8081 (optional, use `--profile tools`)

### 3. Build the project

```bash
./gradlew clean build
```

### 4. Run the application

```bash
./gradlew :api-gateway:bootRun
```

Or with specific profile:

```bash
./gradlew :api-gateway:bootRun --args='--spring.profiles.active=dev'
```

The application will be available at `http://localhost:8080`

## Project Structure

```
virtual-secretary/
├── api-gateway/          # Main runnable application
├── domain-core/          # Shared domain objects
├── tenant/               # Multi-tenancy module
├── telephony/            # Call handling (skeleton)
├── conversation/         # LLM integration (skeleton)
├── booking/              # Appointment management (skeleton)
├── knowledge/            # FAQ & RAG (skeleton)
├── integration/          # External APIs (skeleton)
├── docker-compose.yml    # Local infrastructure
└── build.gradle.kts      # Root build configuration
```

## Development

### Running tests

```bash
./gradlew test
```

### Database migrations

Migrations are located in `api-gateway/src/main/resources/db/migration/`

Flyway runs automatically on application startup.

### Accessing the database

Using Adminer (web UI):
```bash
docker-compose --profile tools up -d adminer
```
Then open http://localhost:8081
- System: PostgreSQL
- Server: postgres
- Username: secretary_user
- Password: dev_password
- Database: virtual_secretary

Using psql:
```bash
docker-compose exec postgres psql -U secretary_user -d virtual_secretary
```

### Accessing Redis

```bash
docker-compose exec redis redis-cli
```

## Environment Profiles

- **dev**: Local development with verbose logging
- **staging**: Staging environment configuration
- **prod**: Production environment with security hardening

## API Endpoints

### Health Check
```bash
curl http://localhost:8080/actuator/health
```

### Metrics
```bash
curl http://localhost:8080/actuator/metrics
```

## Current Status: Etap 0.1 Complete ✅

- [x] Multi-module Gradle project structure
- [x] Java 21 toolchain configured
- [x] Spring Boot 3.4.2 with Spring Cloud 2024.0.0
- [x] PostgreSQL + Redis via Docker Compose
- [x] Database schema initialized via Flyway
- [x] Environment profiles (dev, staging, prod)
- [x] Domain-core module with DDD primitives
- [x] Tenant module with basic multi-tenancy
- [x] Skeleton modules for remaining features
- [x] Build successful with all modules compiling

## Next Steps (Etap 1+)

1. Complete Tenant module with business hours and services
2. Implement Knowledge module with vector search
3. Calendar integration (Google Calendar)
4. Booking domain model
5. Conversation state machine and LLM integration
6. Telephony integration with Twilio
7. Voice processing (STT/TTS)
8. Admin panel (React)

## Contributing

This project follows Domain-Driven Design (DDD) principles and Clean Architecture patterns.

## License

[License details to be added]
