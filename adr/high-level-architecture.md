# Wirtualna Sekretarka AI — High-Level Plan

> **Dokument:** Plan architektoniczny i roadmap rozwoju  
> **Wersja:** 1.0  
> **Data:** Styczeń 2026  
> **Kontekst:** Produkt dla klientów wirtualnego biura

---

## 1. Wizja produktu

### Cel biznesowy
Wirtualna sekretarka AI jako jeden z produktów platformy wirtualnego biura, oferująca:
- Automatyczne odbieranie połączeń telefonicznych w imieniu klienta
- Odpowiadanie na pytania o firmie (FAQ, godziny otwarcia, usługi)
- Umawianie wizyt i rezerwacji w kalendarzu klienta
- Przekierowanie do człowieka gdy AI nie może pomóc

### Docelowi użytkownicy
- **Klienci biura wirtualnego** — małe firmy, freelancerzy, gabinety, salony
- **Firmy zewnętrzne** — jako standalone produkt SaaS

### Synergie z ekosystemem
```
┌─────────────────────────────────────────────────────────────┐
│              PLATFORMA WIRTUALNEGO BIURA                    │
├─────────────────┬─────────────────┬─────────────────────────┤
│  Website Builder │  AI Secretary   │  Automatyzacje (n8n)   │
│  (strony www)    │  (ten produkt)  │  (integracje)          │
├─────────────────┴─────────────────┴─────────────────────────┤
│           Shared: Auth, Tenant Config, Billing              │
└─────────────────────────────────────────────────────────────┘
```

---

## 2. Architektura systemu

### Podejście: Modular Monolith
Zamiast mikroserwisów na start — modularny monolit z jasną separacją, który można później rozdzielić.

**Uzasadnienie:**
- Szybszy development i prostszy deployment
- Jeden język = łatwiejsze utrzymanie dla małego zespołu
- Transakcje bez distributed complexity
- Ekstrakcja do mikroserwisów, gdy będzie realna potrzeba skalowania

### Diagram komponentów

```
┌─────────────────────────────────────────────────────────────────┐
│                      API Gateway (Spring)                       │
├─────────────────────────────────────────────────────────────────┤
│                                                                 │
│  ┌──────────────┐  ┌──────────────┐  ┌────────────────────┐    │
│  │  Telephony   │  │ Conversation │  │     Booking        │    │
│  │   Module     │  │    Module    │  │     Module         │    │
│  │              │  │              │  │                    │    │
│  │ • Twilio     │  │ • LLM orch.  │  │ • Rich domain      │    │
│  │ • Call mgmt  │  │ • STT/TTS    │  │ • Calendar sync    │    │
│  │ • Recording  │  │ • State mgmt │  │ • Confirmations    │    │
│  └──────────────┘  └──────────────┘  └────────────────────┘    │
│                                                                 │
│  ┌──────────────┐  ┌──────────────┐  ┌────────────────────┐    │
│  │    Tenant    │  │  Knowledge   │  │    Integration     │    │
│  │   Module     │  │   Module     │  │      Module        │    │
│  │              │  │              │  │                    │    │
│  │ • Config     │  │ • FAQ/RAG    │  │ • Google Calendar  │    │
│  │ • Isolation  │  │ • Embeddings │  │ • Outlook          │    │
│  │ • Billing    │  │ • Search     │  │ • Webhooks → n8n   │    │
│  └──────────────┘  └──────────────┘  └────────────────────┘    │
│                                                                 │
├─────────────────────────────────────────────────────────────────┤
│                PostgreSQL + pgvector + Redis                    │
└─────────────────────────────────────────────────────────────────┘
```

### Flow rozmowy (real-time path)

```
┌────────┐    ┌─────────┐    ┌─────────┐    ┌─────────┐    ┌─────────┐
│ Twilio │───▶│   STT   │───▶│   LLM   │───▶│ Action  │───▶│   TTS   │
│        │    │Deepgram │    │ Claude  │    │Executor │    │Eleven   │
│        │◀───│         │◀───│         │◀───│         │◀───│ Labs    │
└────────┘    └─────────┘    └─────────┘    └─────────┘    └─────────┘
     │                            │               │
     │                            ▼               ▼
     │                    ┌─────────────┐  ┌───────────┐
     │                    │Conversation │  │ Calendar  │
     │                    │   State     │  │   API     │
     │                    └─────────────┘  └───────────┘
     │                                            │
     ▼                                            ▼
┌─────────────────────────────────────────────────────────────┐
│              ASYNC PATH (post-call) → Webhooks → n8n        │
│  • SMS confirmation  • CRM update  • Email  • Slack notify  │
└─────────────────────────────────────────────────────────────┘
```

---

## 3. Stack technologiczny

### Backend

| Warstwa             | Technologia     | Uzasadnienie                        |
|---------------------|-----------------|-------------------------------------|
| **Język**           | Java 25         | Doświadczenie, ekosystem, Spring AI |
| **Framework**       | Spring Boot 4   | Dojrzały, reactive support          |
| **LLM Integration** | Spring AI       | Java-native, dobra abstrakcja       |
| **Reactive**        | Spring WebFlux  | Real-time streaming                 |
| **Alternatywnie**   | Kotlin (moduły) | Coroutines dla telephony            |

### Bazy danych

| Typ         | Technologia   | Użycie                           |
|-------------|---------------|----------------------------------|
| **Primary** | PostgreSQL 16 | Dane biznesowe, JSONB dla config |
| **Vector**  | pgvector      | Embeddings dla RAG (FAQ search)  |
| **Cache**   | Redis         | Sessions, rate limiting, queues  |

### AI/Voice Services

| Funkcja       | Primary    | Fallback     | Uwagi                               |
|---------------|------------|--------------|-------------------------------------|
| **STT**       | Deepgram   | Azure Speech | Deepgram lepszy real-time           |
| **LLM**       | Claude API | GPT-4o       | Claude lepszy dla structured output |
| **TTS**       | ElevenLabs | Azure Neural | ElevenLabs najlepsze głosy PL       |
| **Telephony** | Twilio     | —            | Najlepsza dokumentacja, SDK         |

### Frontend (Admin Panel)

| Warstwa           | Technologia              |
|-------------------|--------------------------|
| **Framework**     | React 18 + TypeScript    |
| **Build**         | Vite                     |
| **UI Components** | shadcn/ui                |
| **State**         | TanStack Query + Zustand |
| **Real-time**     | WebSocket                |

### Infrastruktura

| Faza           | Hosting                 | Uzasadnienie          |
|----------------|-------------------------|-----------------------|
| **MVP**        | Railway / Render        | Prostota, niski koszt |
| **Production** | AWS ECS / GCP Cloud Run | Skalowalność          |
| **IaC**        | Terraform               | Reproducibility       |

---

## 4. Kluczowe komponenty

### 4.1 Conversation Orchestrator

```java
public class Conversation {
    private ConversationId id;
    private TenantId tenantId;
    private CallerId callerId;
    private ConversationState state;
    private List<Turn> turns;
    private ExtractedSlots slots;
    private Intent currentIntent;
    
    public ConversationResponse processUtterance(
            String transcript, 
            LLMOrchestrator llm,
            ActionExecutor executor) {
        
        // 1. Add turn to history
        turns.add(Turn.user(transcript));
        
        // 2. Get LLM decision (structured JSON output)
        LLMDecision decision = llm.analyze(
            buildContext(), 
            tenant.getSystemPrompt()
        );
        
        // 3. Update state machine
        this.state = state.transition(decision.intent());
        this.slots = slots.merge(decision.extractedSlots());
        
        // 4. Execute action if confidence high enough
        ActionResult result = executeAction(decision, executor);
        
        // 5. Generate response
        turns.add(Turn.assistant(decision.replyText()));
        return new ConversationResponse(decision.replyText(), result);
    }
}
```

### 4.2 LLM Prompt Template

```
System: Jesteś asystentem głosowym firmy {{company_name}}. 

KONTEKST FIRMY:
{{tenant_knowledge_base}}

DOSTĘPNE USŁUGI:
{{services_list}}

GODZINY PRACY: {{business_hours}}

ZASADY:
1. Odpowiadaj krótko (max 2 zdania) — to rozmowa telefoniczna
2. Zawsze potwierdzaj kluczowe dane (data, godzina, imię)
3. Przy rezerwacji zbierz: imię, telefon, usługę, preferowany termin
4. Jeśli nie znasz odpowiedzi — zaproponuj połączenie z człowiekiem
5. Używaj grzecznej, profesjonalnej formy

OBECNY STAN ROZMOWY:
- Intent: {{current_intent}}
- Zebrane dane: {{collected_slots}}
- Historia (ostatnie 3 tury): {{recent_turns}}

OSTATNIA WYPOWIEDŹ DZWONIĄCEGO:
"{{user_utterance}}"

Odpowiedz TYLKO w formacie JSON:
{
  "intent": "info_query|book_appointment|reschedule|cancel|escalate|greeting|goodbye",
  "confidence": 0.0-1.0,
  "slots": {"name": "...", "phone": "...", "service": "...", "datetime": "ISO8601"},
  "action": "none|check_availability|create_booking|update_booking|cancel_booking|lookup_faq|transfer_human",
  "reply_text": "Twoja odpowiedź po polsku",
  "needs_clarification": ["slot_name_if_missing"]
}
```

### 4.3 Multi-tenancy Model

```java
@Entity
public class TenantConfiguration {
    @Id
    private TenantId id;
    
    // Business identity
    private String companyName;
    private String greetingMessage;
    private String voiceId;  // ElevenLabs voice
    
    // Operating hours
    @Embedded
    private BusinessHours businessHours;
    
    // Services offered
    @OneToMany
    private List<ServiceDefinition> services;
    
    // Knowledge base (FAQ)
    @Column(columnDefinition = "jsonb")
    private Map<String, String> faqEntries;
    
    // Calendar integration
    private CalendarIntegration calendarConfig;
    
    // AI customization
    private String customSystemPrompt;
    private EscalationPolicy escalationPolicy;
    
    // Billing
    private PricingPlan plan;
    private int monthlyMinutesUsed;
}
```

### 4.4 Booking Domain Model

```java
// Aggregate Root
public class Appointment {
    private AppointmentId id;
    private TenantId tenantId;
    private CustomerId customerId;
    private ServiceType serviceType;
    private TimeSlot timeSlot;
    private AppointmentStatus status;
    private String calendarEventId;
    private CallId sourceCallId;
    private List<DomainEvent> domainEvents;
    
    public Result<Appointment> reschedule(
            TimeSlot newSlot, 
            AvailabilityChecker checker) {
        if (!checker.isAvailable(newSlot)) {
            return Result.failure("Slot not available");
        }
        this.timeSlot = newSlot;
        this.status = AppointmentStatus.RESCHEDULED;
        domainEvents.add(new AppointmentRescheduled(this));
        return Result.success(this);
    }
}

// Value Object
public record TimeSlot(
    LocalDateTime start, 
    Duration duration
) {
    public TimeSlot {
        Objects.requireNonNull(start);
        Objects.requireNonNull(duration);
        if (duration.isNegative() || duration.isZero()) {
            throw new IllegalArgumentException("Duration must be positive");
        }
    }
    
    public LocalDateTime end() {
        return start.plus(duration);
    }
}
```

---

## 5. Integracja z automatyzacjami (n8n)

### Strategia: Hybrid Approach

```
REAL-TIME (dedykowany kod)     ASYNC (n8n/webhooks)
─────────────────────────      ────────────────────
• Voice processing             • Post-call actions
• STT/TTS streaming           • SMS/Email confirmations  
• LLM orchestration           • CRM updates
• Conversation state          • Reporting
• Latency-critical            • Integrations
```

### Webhook Event Format

```json
{
  "event_id": "evt_abc123",
  "event_type": "booking.created",
  "tenant_id": "tenant_xyz",
  "timestamp": "2026-01-31T14:30:00Z",
  "data": {
    "booking_id": "book_456",
    "customer": {
      "name": "Jan Kowalski",
      "phone": "+48123456789",
      "email": "jan@example.com"
    },
    "service": {
      "id": "svc_haircut",
      "name": "Strzyżenie męskie",
      "duration_minutes": 30
    },
    "scheduled_at": "2026-02-05T10:00:00Z",
    "source": "ai_secretary"
  }
}
```

### Event Types

| Event                  | Trigger             | Typical n8n Actions         |
|------------------------|---------------------|-----------------------------|
| `call.started`         | Incoming call       | Log, notify                 |
| `call.ended`           | Call finished       | CRM update, transcript save |
| `booking.created`      | New appointment     | Calendar, SMS, email        |
| `booking.rescheduled`  | Changed appointment | Calendar update, notify     |
| `booking.cancelled`    | Cancelled           | Calendar, notify            |
| `escalation.requested` | Transfer to human   | Slack alert, queue          |

### n8n Deployment

- **Self-hosted** n8n instance (Docker)
- **Per-tenant workflows** lub shared z routing
- **Template library** dla typowych use cases
- **Możliwość white-label** UI

---

## 6. Roadmap rozwoju

### Phase 0: Proof of Concept (2 tygodnie)

**Cel:** Walidacja end-to-end flow

**Scope:**
- [ ] Twilio webhook przyjmujący połączenia
- [ ] Deepgram STT streaming
- [ ] Claude API z basic promptem
- [ ] ElevenLabs TTS response
- [ ] Jeden hardcoded scenariusz (np. godziny otwarcia)
- [ ] Brak UI, brak multi-tenancy

**Deliverable:** Działający prototyp do demo

---

### Phase 1: MVP (6-8 tygodni)

**Cel:** Produkt gotowy dla 2-3 pilot klientów

**Scope:**

**Backend:**
- [ ] Modular monolith setup (Spring Boot)
- [ ] Telephony module (Twilio integration)
- [ ] Conversation module (state machine + LLM)
- [ ] Booking module (domain model + persistence)
- [ ] Basic tenant configuration
- [ ] Google Calendar integration

**AI/Voice:**
- [ ] 3 intents: FAQ, book_appointment, transfer_human
- [ ] Slot-filling flow dla rezerwacji
- [ ] Consent IVR na początku rozmowy
- [ ] Basic error handling / fallbacks

**Frontend (Admin Panel):**
- [ ] Tenant configuration (godziny, usługi, FAQ)
- [ ] Lista rezerwacji
- [ ] Historia połączeń

**Integrations:**
- [ ] SMS confirmation (Twilio)
- [ ] Basic webhook events

**Infrastructure:**
- [ ] Railway/Render deployment
- [ ] PostgreSQL + Redis setup
- [ ] Basic monitoring (logs, errors)

**Deliverable:** Działający produkt dla pilot klientów

---

### Phase 2: Production Ready (8-10 tygodni)

**Scope:**
- [ ] Full multi-tenancy z izolacją danych
- [ ] Microsoft 365 / Outlook calendar
- [ ] Voice customization (ElevenLabs cloning)
- [ ] Analytics dashboard (call metrics, success rates)
- [ ] Billing integration (Stripe)
- [ ] n8n integration z template library
- [ ] Improved NLU dla edge cases
- [ ] Call recording z retention policy
- [ ] RODO compliance (consent, data deletion)

**Deliverable:** Produkt gotowy do komercjalizacji

---

### Phase 3: Scale & Expand (ongoing)

**Scope:**
- [ ] Outbound calls (reminders, follow-ups)
- [ ] WhatsApp / SMS channels
- [ ] CRM integrations (HubSpot, Pipedrive)
- [ ] Mobile app dla end-customers (Kotlin/Swift)
- [ ] Multi-language support
- [ ] White-label dla partnerów
- [ ] Advanced analytics (sentiment, quality scoring)

---

## 7. Szacunkowe koszty

### Koszty operacyjne (per 1000 minut rozmów/miesiąc)

| Komponent | Provider   | Koszt USD    |
|-----------|------------|--------------|
| Telephony | Twilio     | $15-25       |
| STT       | Deepgram   | $12-15       |
| LLM       | Claude API | $20-40       |
| TTS       | ElevenLabs | $22-30       |
| Hosting   | Railway    | $20-50       |
| **TOTAL** |            | **~$90-160** |

### Sugerowany pricing dla klientów

| Plan       | Minuty/mies | Cena PLN | Margin |
|------------|-------------|----------|--------|
| Starter    | 100         | 149      | ~65%   |
| Business   | 500         | 499      | ~70%   |
| Pro        | 1500        | 999      | ~75%   |
| Enterprise | Custom      | Custom   | Custom |

---

## 8. Ryzyka i mitygacje

| Ryzyko                  | Prawdopodobieństwo | Impact | Mitygacja                           |
|-------------------------|--------------------|--------|-------------------------------------|
| Latency > 2s            | Średnie            | Wysoki | Streaming, caching, pre-loading     |
| Słaba jakość STT dla PL | Średnie            | Wysoki | Azure jako fallback, fine-tuning    |
| LLM hallucinations      | Średnie            | Średni | Guardrails, confidence thresholds   |
| Twilio outage           | Niskie             | Wysoki | Monitoring, manual fallback         |
| RODO compliance         | Niskie             | Wysoki | Consent flow, retention policy, DPO |
| Cost overruns           | Średnie            | Średni | Usage limits, monitoring, alerts    |

---

## 9. Definition of Done — MVP

MVP jest gotowe gdy:

- [ ] Klient może zadzwonić i usłyszeć powitanie
- [ ] AI odpowiada na pytania o godziny otwarcia
- [ ] AI zbiera dane do rezerwacji (imię, telefon, termin, usługa)
- [ ] Rezerwacja pojawia się w Google Calendar klienta
- [ ] Dzwoniący otrzymuje SMS z potwierdzeniem
- [ ] Admin panel pozwala skonfigurować podstawowe dane firmy
- [ ] Działa dla 2-3 pilot klientów bez major issues
- [ ] Średni czas odpowiedzi < 2 sekundy
- [ ] Success rate rezerwacji > 70%

---

## 10. Następne kroki

### Tydzień 1-2: PoC
1. Setup projektu Spring Boot
2. Konto Twilio + webhook
3. Integracja Deepgram STT
4. Integracja Claude API
5. Integracja ElevenLabs TTS
6. Test end-to-end flow

### Tydzień 3-4: Foundation
1. Domain model (Conversation, Booking, Tenant)
2. PostgreSQL schema
3. Basic conversation state machine
4. Google Calendar OAuth + API

### Tydzień 5-8: MVP Features
1. Full slot-filling flow
2. Admin panel (React)
3. Multi-tenant basics
4. SMS confirmations
5. Pilot deployment

---

## Appendix A: Przydatne zasoby

### Dokumentacja
- [Twilio Programmable Voice](https://www.twilio.com/docs/voice)
- [Deepgram Streaming API](https://developers.deepgram.com/docs/streaming)
- [Anthropic Claude API](https://docs.anthropic.com/claude/reference)
- [ElevenLabs API](https://elevenlabs.io/docs/api-reference)
- [Spring AI](https://docs.spring.io/spring-ai/reference/)
- [Google Calendar API](https://developers.google.com/calendar/api)

### Repozytoria referencyjne
- [Pipecat](https://github.com/pipecat-ai/pipecat) — voice AI framework
- [Vocode](https://github.com/vocodedev/vocode-core) — voice agents
- [LangChain4j](https://github.com/langchain4j/langchain4j) — LLM dla Java
