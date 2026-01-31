# High-Level Plan Developmentu - Wirtualna Sekretarka AI

Przygotowałem szczegółowy plan, który uwzględnia zależności między modułami i zapewnia inkrementalny rozwój z możliwością testowania na każdym etapie.

---

## Etap 0: Foundation & Infrastructure Setup (Tydzień 1)

**Cel:** Przygotowanie stabilnego fundamentu technicznego

### 0.1 Project Bootstrap
- Setup projektu Spring Boot 4 z Java 25
- Konfiguracja multi-module Maven/Gradle (moduły: api-gateway, telephony, conversation, booking, tenant, knowledge, integration, domain-core)
- Połączenie z PostgreSQL i Redis
- Konfiguracja profili środowiskowych (dev, staging, prod)
- Setup Docker Compose dla local development

### 0.2 Shared Infrastructure
- Core domain objects (ValueObjects, DomainEvents, Result type)
- Exception handling strategy i GlobalExceptionHandler
- Logging infrastructure (Slf4j + structured logging)
- Configuration management (@ConfigurationProperties)
- Basic security setup (Spring Security, API keys)

### 0.3 Database Schema Foundation
- Schema dla multi-tenancy (tenant_id w każdej tabeli)
- Flyway/Liquibase migrations setup
- Podstawowe tabele: tenants, users, api_keys

**Deliverable:** Działający szkielet aplikacji z połączeniem do baz danych

---

## Etap 1: Tenant Module (Tydzień 1-2)

**Cel:** Multi-tenancy jako fundament dla wszystkich innych modułów

### 1.1 Domain Model
- Aggregate: TenantConfiguration z BusinessHours, ServiceDefinition
- Repository interface z metodami per-tenant
- TenantContext (ThreadLocal) dla izolacji danych

### 1.2 API Layer
- REST endpoints: CRUD dla tenant configuration
- DTO mappers (MapStruct)
- Validation rules dla business hours, services

### 1.3 Database
- Tabele: tenants, business_hours, services, tenant_settings
- Indexes dla tenant_id
- Sample data seeder dla testów

**Deliverable:** API pozwalające zarządzać konfiguracją tenantów

---

## Etap 2: Knowledge Module (Tydzień 2)

**Cel:** Baza wiedzy (FAQ) z możliwością semantycznego wyszukiwania

### 2.1 Domain Model
- Entity: KnowledgeEntry z question, answer, category
- Value Object: Embedding (vector representation)
- Service: KnowledgeSearchService

### 2.2 Vector Search Setup
- Instalacja pgvector extension
- Schema dla embeddings (table + vector index)
- Integracja z OpenAI Embeddings API (via Spring AI)
- Similarity search queries

### 2.3 API Layer
- CRUD dla FAQ entries
- Endpoint do semantic search
- Bulk import z CSV/JSON

**Deliverable:** System FAQ z wyszukiwaniem semantycznym

---

## Etap 3: Integration Module - Calendar (Tydzień 2-3)

**Cel:** Dwukierunkowa synchronizacja z Google Calendar

### 3.1 OAuth Flow
- Google OAuth2 setup (Spring Security OAuth2 Client)
- Token storage per tenant
- Refresh token handling

### 3.2 Calendar Service
- Interface: CalendarIntegration (strategia dla różnych providerów)
- Implementation: GoogleCalendarService
- Operations: checkAvailability, createEvent, updateEvent, deleteEvent

### 3.3 Availability Logic
- AvailabilityChecker z uwzględnieniem business hours
- Slot generation (np. co 30 min w godzinach pracy)
- Conflict detection

**Deliverable:** Działająca integracja z Google Calendar

---

## Etap 4: Booking Module - Domain Core (Tydzień 3-4)

**Cel:** Bogaty model domenowy dla zarządzania rezerwacjami

### 4.1 Rich Domain Model
- Aggregate Root: Appointment z business logic
- Value Objects: TimeSlot, CustomerId, ServiceType, AppointmentStatus
- Domain Services: BookingService, ReschedulingPolicy
- Domain Events: AppointmentCreated, AppointmentRescheduled, AppointmentCancelled

### 4.2 Repository & Persistence
- AppointmentRepository (Spring Data JPA)
- Event Store dla domain events
- Outbox pattern dla niezawodnych webhooków

### 4.3 Application Services
- BookingApplicationService (orchestration)
- Command handlers: CreateBooking, RescheduleBooking, CancelBooking
- Query services dla widoków

**Deliverable:** Pełna funkcjonalność zarządzania rezerwacjami

---

## Etap 5: Conversation Module - Core (Tydzień 4-5)

**Cel:** State machine i orchestrator dla rozmów

### 5.1 Conversation State Machine
- States: GREETING, INFO_QUERY, SLOT_FILLING, CONFIRMATION, ESCALATION, GOODBYE
- Transitions z walidacją
- State persistence (Redis dla active, PostgreSQL dla history)

### 5.2 Conversation Domain
- Aggregate: Conversation z Turn history
- Value Objects: Intent, ConversationSlot, Confidence
- Service: SlotValidator

### 5.3 Conversation Orchestrator
- ConversationOrchestrator - główna logika flow
- Slot-filling engine
- Clarification logic
- Confidence threshold handling

**Deliverable:** Kompletny mechanizm zarządzania stanem rozmowy

---

## Etap 6: Conversation Module - LLM Integration (Tydzień 5)

**Cel:** Integracja z Claude API i strukturyzowane outputy

### 6.1 LLM Orchestrator
- LLMService interface (abstrakcja)
- ClaudeService implementation (Spring AI)
- Prompt template engine z placeholder substitution

### 6.2 Structured Output Parsing
- JSON Schema dla LLM response
- Parser z error handling
- Fallback strategies dla malformed JSON

### 6.3 Context Management
- Konwersja Conversation do LLM context
- Token counting i truncation strategia
- System prompt per tenant (customization)

**Deliverable:** Działające wywołania LLM ze structured outputs

---

## Etap 7: Telephony Module - Infrastructure (Tydzień 6)

**Cel:** Obsługa połączeń przez Twilio

### 7.1 Twilio Integration
- Webhook endpoints (incoming call, status callbacks)
- TwiML generation dla call flow
- Call recording configuration
- SIP/WebRTC setup

### 7.2 Call Management
- Entity: Call z metadata (caller_id, duration, recording_url)
- CallService dla lifecycle management
- Call status tracking

### 7.3 Media Streaming Setup
- WebSocket handler dla Twilio Media Streams
- Audio buffer management
- Bidirectional audio flow

**Deliverable:** System odbierający i zarządzający połączeniami

---

## Etap 8: Telephony Module - Voice Processing (Tydzień 6-7)

**Cel:** Real-time STT i TTS

### 8.1 STT Integration (Deepgram)
- WebSocket client dla Deepgram streaming
- Audio chunk processing (mulaw → linear PCM conversion)
- Transcript accumulation i finalization
- Interim vs final results handling

### 8.2 TTS Integration (ElevenLabs)
- Text-to-speech request builder
- Voice selection per tenant
- Audio streaming response
- Latency optimization (streaming, caching)

### 8.3 Voice Pipeline
- VoiceProcessor orchestrator
- Pipeline: Twilio → STT → LLM → TTS → Twilio
- Error handling i fallbacks
- Latency monitoring

**Deliverable:** End-to-end voice processing pipeline

---

## Etap 9: Action Executor (Tydzień 7)

**Cel:** Wykonywanie akcji na podstawie LLM decisions

### 9.1 Action Framework
- Interface: Action<T> (Strategy pattern)
- Actions: CheckAvailability, CreateBooking, LookupFAQ, TransferHuman
- ActionExecutor z registry pattern

### 9.2 Integration Layer
- ActionResult z success/failure
- Transactional boundaries
- Rollback strategies

### 9.3 Action Implementations
- CheckAvailabilityAction → CalendarService
- CreateBookingAction → BookingService
- LookupFAQAction → KnowledgeService
- TransferHumanAction → Twilio transfer

**Deliverable:** System wykonywania akcji z LLM decisions

---

## Etap 10: End-to-End Integration (Tydzień 7-8)

**Cel:** Połączenie wszystkich modułów w działający flow

### 10.1 Main Call Flow
- Incoming call → Greeting → Conversation loop → Action execution → Goodbye
- Error recovery na każdym etapie
- Graceful degradation

### 10.2 Testing Scenarios
- Scenario 1: FAQ query (godziny otwarcia)
- Scenario 2: Complete booking flow
- Scenario 3: Escalation to human
- Edge cases: poor audio, ambiguous input, no availability

### 10.3 Performance Tuning
- Latency profiling
- Connection pooling optimization
- Redis caching strategy
- Parallel processing gdzie możliwe

**Deliverable:** Działający end-to-end flow dla podstawowych scenariuszy

---

## Etap 11: Webhook & Async Processing (Tydzień 8)

**Cel:** Post-call actions i integracje

### 11.1 Event Publishing
- Event publisher (ApplicationEventPublisher)
- Webhook dispatcher z retry logic
- Event schema definitions

### 11.2 Outbox Pattern
- Outbox table dla niezawodności
- Background job dla outbox processing
- Dead letter queue

### 11.3 SMS Notifications
- Twilio SMS integration
- Template engine dla wiadomości
- Booking confirmation SMS

**Deliverable:** Asynchroniczne powiadomienia i webhooks

---

## Etap 12: Admin Panel - Foundation (Tydzień 8-9)

**Cel:** React frontend dla zarządzania

### 12.1 Project Setup
- Vite + React 18 + TypeScript
- shadcn/ui components
- TanStack Query setup
- Zustand dla global state
- React Router

### 12.2 Authentication & Layout
- Login page z JWT
- Protected routes
- Main layout z navigation
- Tenant context provider

### 12.3 API Client
- Axios setup z interceptors
- Type-safe API client (z OpenAPI/Swagger)
- Query hooks dla TanStack Query

**Deliverable:** Działający szkielet frontendowy

---

## Etap 13: Admin Panel - Core Features (Tydzień 9-10)

**Cel:** Kluczowe ekrany administracyjne

### 13.1 Tenant Configuration
- Form dla company details
- Business hours editor (visual time picker)
- Services management (CRUD table)
- Voice selection

### 13.2 Appointments View
- Lista rezerwacji (filtry: status, date range)
- Detail view
- Actions: reschedule, cancel
- Calendar view (opcjonalnie)

### 13.3 Call History
- Lista połączeń
- Transcript viewer
- Audio playback
- Stats dashboard (podstawowe)

**Deliverable:** Kompletny admin panel dla MVP

---

## Etap 14: Testing & Quality (Tydzień 10)

**Cel:** Zapewnienie jakości przed pilotażem

### 14.1 Unit Tests
- Domain model tests (100% coverage)
- Service layer tests
- Mock dla external APIs

### 14.2 Integration Tests
- Database repositories
- API endpoints (MockMvc)
- WebSocket handlers

### 14.3 E2E Tests
- Playwright/Cypress dla frontend
- Postman/REST Assured dla API
- Simulated call flow

**Deliverable:** Test coverage >80%, zero critical bugs

---

## Etap 15: Deployment & Monitoring (Tydzień 10-11)

**Cel:** Production-ready deployment

### 15.1 Infrastructure
- Railway/Render deployment setup
- Environment variables management
- SSL certificates

### 15.2 Monitoring
- Application logs (centralizowane)
- Error tracking (Sentry)
- Metrics (Prometheus + Grafana lub built-in)
- Uptime monitoring

### 15.3 Operational Readiness
- Health checks endpoints
- Database backup strategy
- Incident response playbook
- Documentation dla operations

**Deliverable:** Produkcyjne środowisko z monitoringiem

---

## Podsumowanie Timeline

```
Week 1:    Foundation + Tenant + Knowledge
Week 2-3:  Calendar Integration
Week 3-4:  Booking Domain
Week 4-5:  Conversation Core + LLM
Week 6-7:  Telephony + Voice Processing
Week 7-8:  Integration + Actions + Webhooks
Week 8-10: Admin Panel
Week 10-11: Testing + Deployment

TOTAL: ~11 tygodni do MVP
```

---

## Kluczowe Decyzje Architektoniczne Do Potwierdzenia

1. **Monorepo vs Multi-repo?** Sugeruję monorepo (łatwiejsze shared types)
2. **Gradle vs Maven?** Gradle dla lepszej modularyzacji
3. **Reactive (WebFlux) od początku czy tylko dla telephony?** Sugeruję WebFlux tylko dla telephony module, reszta tradycyjnie
4. **Event Sourcing dla Conversation?** Na MVP: NIE, ale projektować z myślą o przyszłej migracji
5. **Frontend deployment osobno czy razem?** Osobno (Vercel/Netlify dla frontu)

---

Jesteś gotowy przejść do szczegółów któregoś z etapów? Sugeruję zacząć od **Etapu 0-1** (Foundation + Tenant Module), żeby mieć solidny fundament.