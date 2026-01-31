# Knowledge Module - Domain Model

## Implementacja: Etap 2.1

Status: **Ukończony** ✅

### Co zostało zaimplementowane

#### 1. Value Objects

**`KnowledgeCategory`**
- Reprezentuje kategorię wpisu wiedzy
- Walidacja: długość max 100 znaków, dozwolone znaki: litery, cyfry, spacje, `_`, `-`, `/`
- Fabryki: `of(String)`, `general()`

**`Embedding`**
- Reprezentuje wektorową reprezentację tekstu (dla semantic search)
- Wspiera embeddingi OpenAI: 1536 wymiarów (ada-002, 3-small) lub 3072 wymiary (3-large)
- Metody:
  - `cosineSimilarity(Embedding)` - oblicza podobieństwo cosinusowe
  - `toPgVectorString()` - konwersja do formatu PostgreSQL pgvector
  - `toArray()` - defensive copy wektora

#### 2. Entity (Aggregate Root)

**`KnowledgeEntry`**
- Główny agregat reprezentujący wpis w bazie wiedzy
- Pola:
  - `question` - pytanie (5-1000 znaków)
  - `answer` - odpowiedź (5-5000 znaków)
  - `category` - kategoria wpisu
  - `embeddingVector` - wektor embedingu (vector(1536) w PostgreSQL)
  - `isActive` - czy wpis jest aktywny
  - `metadata` - dodatkowe metadane (JSONB)
  - `tenantId` - identyfikator tenanta (multi-tenancy)

- Business logic:
  - `updateQuestion()`, `updateAnswer()`, `updateCategory()`
  - `setEmbedding()` - ustawienie embedingu
  - `activate()`, `deactivate()` - zarządzanie statusem
  - `calculateSimilarity(KnowledgeEntry)` - obliczanie podobieństwa między wpisami

- Walidacja:
  - Pytanie: min 5, max 1000 znaków
  - Odpowiedź: min 5, max 5000 znaków

- Indeksy:
  - `idx_knowledge_tenant_category` - dla szybkiego filtrowania po kategorii
  - `idx_knowledge_tenant_active` - dla szybkiego filtrowania aktywnych wpisów

#### 3. Domain Service

**`KnowledgeSearchService`** (interface)
- Interfejs dla operacji wyszukiwania wiedzy
- Metody:
  - `semanticSearch()` - wyszukiwanie semantyczne po embeddingu
  - `searchByCategory()` - wyszukiwanie po kategorii
  - `textSearch()` - wyszukiwanie pełnotekstowe
  - `findSimilarEntries()` - znajdowanie duplikatów/podobnych wpisów

- Zagnieżdżony record: `KnowledgeSearchResult`
  - Para: wpis + similarity score
  - Helper methods: `isHighConfidence()`, `isMediumConfidence()`, `isLowConfidence()`

### Struktura katalogów

```
knowledge/src/main/java/com/worksphere/secretary/knowledge/
├── domain/
│   ├── KnowledgeEntry.java         (Aggregate Root)
│   ├── KnowledgeCategory.java      (Value Object)
│   ├── Embedding.java              (Value Object)
│   └── KnowledgeSearchService.java (Domain Service interface)
└── application/
    (puste - do implementacji w następnych etapach)
```

### Zależności projektu

```kotlin
dependencies {
    implementation(project(":domain-core"))
    implementation(project(":tenant"))
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
}
```

### Następne kroki (Etap 2.2: Vector Search Setup)

1. Instalacja pgvector extension w PostgreSQL
2. Migracja Flyway/Liquibase dla tabeli `knowledge_entries`
3. Implementacja `KnowledgeRepository` (Spring Data JPA)
4. Implementacja `KnowledgeSearchService` (infrastruktura)
5. Integracja z OpenAI Embeddings API (Spring AI)

### Etap 2.3: API Layer

1. REST endpoints (CRUD dla knowledge entries)
2. DTO mappers (MapStruct)
3. Endpoint do semantic search
4. Bulk import z CSV/JSON

---

**Wersja:** 1.0
**Data:** 2026-01-31
**Status:** Domain Model ukończony, gotowy do etapu 2.2