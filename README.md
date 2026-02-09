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
├── telephony/            # Call handling & voice processing
├── conversation/         # LLM integration & state machine
├── booking/              # Appointment management (in progress)
├── knowledge/            # FAQ & RAG with vector search
├── integration/          # External APIs (partial)
├── docker-compose.yml    # Local infrastructure
└── build.gradle.kts      # Root build configuration
```

## Key Features Implemented

### Voice Processing Pipeline
- Real-time STT (Speech-to-Text) integration ready
- LLM orchestration with conversation state management
- TTS (Text-to-Speech) with fallback strategies
- Bidirectional audio streaming support

### Error Handling & Resilience
- Graceful degradation with 3-level system (NORMAL → MINOR → MODERATE → CRITICAL)
- Auto-escalation after 3 consecutive errors
- Fallback to Twilio TTS when primary TTS fails
- Comprehensive error tracking per call stream

### Conversation Features
- Initial greeting flow (AI-generated or default)
- Goodbye flow with proper call termination
- Silence detection with "Are you still there?" prompts
- Conversation timeout handling
- Low confidence detection and clarification

### Monitoring & Observability
- Prometheus metrics export
- Real-time call metrics tracking
- Performance monitoring with configurable alerts
- Comprehensive logging infrastructure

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

### Prometheus Metrics
```bash
curl http://localhost:8080/actuator/prometheus
```

## Testing

### Test Coverage

The project has comprehensive test coverage across all modules:

- **Total Tests**: 116 across all modules
- **Telephony Module**: 71 integration/E2E tests (most comprehensive)
- **Integration Test Suites**: 5 comprehensive test suites
  - HappyPathIntegrationTest (4 tests)
  - ErrorRecoveryIntegrationTest (7 tests)
  - GracefulDegradationTest (6 tests)
  - EscalationFlowIntegrationTest (12 tests)
  - TimeoutHandlingIntegrationTest (6 tests)
- **E2E Test Suites**:
  - CallFlowE2ETest (comprehensive call flow scenarios)
  - EdgeCaseE2ETest (edge case handling)
  - ScenarioBasedE2ETest (real-world scenarios)
  - PerformanceLoadTest (load and performance validation)

### Test Results

✅ **All 35 critical integration tests passing (100%)**

### Running Tests

Run all tests:
```bash
./gradlew test
```

Run tests for specific module:
```bash
./gradlew :telephony:test
./gradlew :conversation:test
./gradlew :booking:test
```

Run only integration tests:
```bash
./gradlew :telephony:test --tests "*IntegrationTest"
```

Run E2E tests:
```bash
./gradlew :telephony:test --tests "*E2ETest"
```

## Performance & Monitoring

### Metrics Endpoint

Performance metrics are exported via Prometheus format:
```bash
curl http://localhost:8080/actuator/prometheus
```

### Key Metrics

- `voice_stt_latency_avg` - Average Speech-to-Text latency
- `voice_llm_latency_avg` - Average LLM processing latency
- `voice_tts_latency_avg` - Average Text-to-Speech latency
- `voice_pipeline_latency_avg` - Average end-to-end pipeline latency
- `voice_calls_active` - Number of active calls

### Performance Optimizations

Implemented optimizations:
- Async thread pool (20 core threads, 50 max)
- HTTP connection pooling (100 total connections, 20 per route)
- Redis-backed database caching with configurable TTL
- Prometheus metrics for production observability

**Target Performance**: <2000ms average pipeline latency (20%+ improvement from baseline)

## Current Status: Multiple Stages Complete ✅

### Completed Stages

- ✅ **Etap 0: Foundation & Infrastructure Setup** (0.1, 0.2, 0.3)
- ✅ **Etap 1: Tenant Module**
- ✅ **Etap 2: Knowledge Module**
- ✅ **Etap 5: Conversation Module - Core**
- ✅ **Etap 6: Conversation Module - LLM Integration**
- ✅ **Etap 7: Telephony Module - Infrastructure**
- ✅ **Etap 8: Telephony Module - Voice Processing**
- ✅ **Etap 9: Action Executor**
- ✅ **Etap 10: End-to-End Integration** (10.1, 10.3)
- ✅ **Etap 12: Admin Panel - Foundation**
- ✅ **Etap 14: Testing & Quality** (14.1, 14.2, 14.3)

### Partial Implementation

- ⚠️ **Etap 3: Integration Module - Calendar** (infrastructure ready, Google Calendar pending)
- ⚠️ **Etap 4: Booking Module** (domain model exists, full implementation pending)
- ⚠️ **Etap 11: Webhook & Async Processing** (outbox pattern ready, full webhook dispatcher pending)
- ⚠️ **Etap 13: Admin Panel - Core Features** (multiple features implemented, refinement ongoing)
- ⚠️ **Etap 15: Deployment & Monitoring** (metrics ready, production deployment pending)

### Etap 0: Foundation & Infrastructure Setup ✅

- [x] Multi-module Gradle project structure
- [x] Java 21 toolchain configured
- [x] Spring Boot 3.4.2 with Spring Cloud 2024.0.0
- [x] PostgreSQL + Redis via Docker Compose
- [x] Database schema initialized via Flyway
- [x] Environment profiles (dev, staging, prod)
- [x] Domain-core module with DDD primitives (ValueObjects, DomainEvents, Result type)
- [x] Global exception handling strategy
- [x] Structured logging infrastructure
- [x] Configuration management with @ConfigurationProperties
- [x] Build successful with all modules compiling

### Etap 1: Tenant Module ✅

- [x] Domain model: TenantConfiguration aggregate with BusinessHours, ServiceDefinition
- [x] Repository interfaces with per-tenant isolation
- [x] TenantContext for thread-local tenant isolation
- [x] REST API endpoints for CRUD operations
- [x] Database schema with tenant_id indexing
- [x] EscalationPolicy and CalendarIntegration support

### Etap 2: Knowledge Module ✅

- [x] Domain model: KnowledgeEntry entity with question, answer, category
- [x] pgvector extension integration for vector search
- [x] Embedding service with OpenAI integration
- [x] KnowledgeSearchService for semantic search
- [x] Repository layer with similarity search queries
- [x] API layer for FAQ management

### Etap 5: Conversation Module - Core ✅

- [x] Conversation state machine (GREETING, INFO_QUERY, SLOT_FILLING, CONFIRMATION, ESCALATION, GOODBYE)
- [x] State persistence (Redis for active, PostgreSQL for history)
- [x] Conversation aggregate with Turn history
- [x] Value objects: Intent, ConversationSlot, Confidence
- [x] ConversationOrchestrator for flow management
- [x] Slot-filling engine and clarification logic

### Etap 6: Conversation Module - LLM Integration ✅

- [x] ClaudeNaturalLanguageUnderstanding service
- [x] Prompt template engine (ClaudePromptBuilder)
- [x] Context management with token counting (ClaudeTokenCounter)
- [x] Context truncation strategy (ClaudeContextTruncator)
- [x] Structured output parsing (ClaudeResponseParser)
- [x] Error handling with fallback strategies
- [x] JSON Schema validation for LLM responses

### Etap 7: Telephony Module - Infrastructure ✅

- [x] Twilio webhook endpoints (incoming call, status callbacks)
- [x] TwiML generation for call flow
- [x] Call entity with metadata tracking
- [x] CallService for lifecycle management
- [x] WebSocket handler for Twilio Media Streams
- [x] Bidirectional audio streaming support

### Etap 8: Telephony Module - Voice Processing ✅

- [x] STT (Speech-to-Text) integration ready
- [x] TTS (Text-to-Speech) integration with ElevenLabs
- [x] Audio format conversion (mulaw ↔ PCM)
- [x] VoiceProcessingOrchestrator pipeline
- [x] Latency monitoring and metrics
- [x] Error handling with fallback to Twilio TTS

### Etap 9: Action Executor ✅

- [x] Action framework with Strategy pattern
- [x] ActionExecutor with registry pattern
- [x] Action implementations: CheckAvailability, CreateBooking, LookupFAQ, TransferHuman
- [x] ActionResult with success/failure handling
- [x] Integration with domain services
- [x] ActionOrchestrationService for coordination

### Etap 10: End-to-End Call Flow Integration ✅

- [x] Phase 1: Initial greeting flow (AI-generated and default)
- [x] Phase 2: Goodbye flow with proper call termination
- [x] Phase 3: Error recovery with auto-escalation
- [x] Phase 4: Graceful degradation (3-level system)
- [x] Phase 5: Timeout handling with silence detection
- [x] Phase 6: Complete E2E test suite (35/35 tests passing)

### Etap 10.3: Performance Tuning ✅

- [x] Async thread pool configuration (20 core, 50 max threads)
- [x] HTTP connection pooling (100 total connections, 20 per route)
- [x] Database query caching with Redis (TTL-based)
- [x] Prometheus metrics export (voice latency, active calls)
- [x] Performance monitoring infrastructure
- ⏸️ Parallel LLM-TTS processing (deferred - sequential dependency)
- ⏸️ Cache pre-warming (skipped - cost considerations)

### Etap 12: Admin Panel - Foundation ✅

- [x] Vite + React 18 + TypeScript project setup
- [x] shadcn/ui components integration
- [x] TanStack Query for data fetching
- [x] Zustand for global state management
- [x] React Router with protected routes
- [x] Authentication pages (login, JWT handling)
- [x] Main layout with navigation
- [x] API client with TypeScript types
- [x] Feature modules: auth, tenants, calls, dashboard, knowledge, appointments

### Etap 14: Testing & Quality ✅

**14.1 Unit Tests:**
- [x] Domain model tests with high coverage
- [x] Service layer tests with mocked dependencies
- [x] Mock implementations for external APIs

**14.2 Integration Tests:**
- [x] Database repository integration tests
- [x] API endpoint tests (MockMvc)
- [x] WebSocket handler tests
- [x] Service integration tests

**14.3 E2E Tests:**
- [x] Comprehensive integration test suite (35 critical tests)
- [x] E2E test scenarios: call flows, edge cases, real-world scenarios
- [x] Performance and load testing
- [x] 100% passing rate across all critical tests
- [x] Total test coverage: 116 tests across all modules
- [x] Test suites: HappyPath, ErrorRecovery, GracefulDegradation, Escalation, Timeout

## Next Steps

### Completed ✅
1. ✅ **Etap 0**: Foundation & Infrastructure (0.1, 0.2, 0.3)
2. ✅ **Etap 1**: Tenant module with business hours and services
3. ✅ **Etap 2**: Knowledge module with vector search (pgvector)
4. ✅ **Etap 5**: Conversation state machine
5. ✅ **Etap 6**: LLM integration (Claude API)
6. ✅ **Etap 7**: Telephony infrastructure (Twilio)
7. ✅ **Etap 8**: Voice processing (STT/TTS) with error recovery
8. ✅ **Etap 9**: Action Executor framework
9. ✅ **Etap 10**: End-to-end integration (10.1, 10.3)
10. ✅ **Etap 12**: Admin panel foundation (React + TypeScript)
11. ✅ **Etap 14**: Testing & Quality (14.1, 14.2, 14.3)

### In Progress / Planned
1. **Etap 3**: Complete Calendar integration (Google Calendar OAuth)
2. **Etap 4**: Complete Booking module implementation
3. **Etap 11**: Complete Webhook & async processing (full dispatcher, retry logic)
4. **Etap 13**: Admin panel core features (refinement and completion)
5. **Etap 15**: Production deployment and monitoring setup
6. Manual testing with real Twilio/ElevenLabs integration
7. Load testing and performance validation

## Contributing

This project follows Domain-Driven Design (DDD) principles and Clean Architecture patterns.

## License

[License details to be added]
