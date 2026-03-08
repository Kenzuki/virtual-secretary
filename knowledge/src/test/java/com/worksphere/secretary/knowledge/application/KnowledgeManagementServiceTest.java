package com.worksphere.secretary.knowledge.application;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.domain.core.Result;
import com.worksphere.secretary.knowledge.api.dto.BulkImportRequest;
import com.worksphere.secretary.knowledge.api.dto.BulkImportResponse;
import com.worksphere.secretary.knowledge.api.dto.CreateKnowledgeEntryRequest;
import com.worksphere.secretary.knowledge.api.dto.UpdateKnowledgeEntryRequest;
import com.worksphere.secretary.knowledge.api.mapper.KnowledgeMapper;
import com.worksphere.secretary.knowledge.domain.Embedding;
import com.worksphere.secretary.knowledge.domain.EmbeddingService;
import com.worksphere.secretary.knowledge.domain.EmbeddingType;
import com.worksphere.secretary.knowledge.domain.KnowledgeCategory;
import com.worksphere.secretary.knowledge.domain.KnowledgeEntry;
import com.worksphere.secretary.knowledge.infrastructure.embedding.TenantEmbeddingRateLimiter;
import com.worksphere.secretary.knowledge.infrastructure.persistence.KnowledgeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class KnowledgeManagementServiceTest {

    @Mock
    private KnowledgeRepository knowledgeRepository;

    @Mock
    private KnowledgeMapper knowledgeMapper;

    @Mock
    private EmbeddingService embeddingService;

    private KnowledgeManagementService service;
    private TenantId tenantId;

    @BeforeEach
    void setUp() {
        service = new KnowledgeManagementService(
            knowledgeRepository, knowledgeMapper, embeddingService, Optional.empty()
        );
        tenantId = TenantId.of(UUID.randomUUID());
    }

    @Test
    void testCreateKnowledgeEntry_WithSuccessfulEmbedding() {
        // Given
        CreateKnowledgeEntryRequest request = new CreateKnowledgeEntryRequest(
            "What is REST?",
            "Representational State Transfer",
            "general",
            null
        );

        KnowledgeEntry entry = new KnowledgeEntry(
            tenantId,
            request.question(),
            request.answer(),
            KnowledgeCategory.of(request.category())
        );

        Embedding embedding = createTestEmbedding();

        when(knowledgeMapper.toEntity(request, tenantId)).thenReturn(entry);
        when(embeddingService.generateEmbedding(anyString(), any(EmbeddingType.class))).thenReturn(Result.success(embedding));
        when(knowledgeRepository.save(any(KnowledgeEntry.class))).thenReturn(entry);

        // When
        Result<KnowledgeEntry> result = service.createKnowledgeEntry(tenantId, request);

        // Then
        assertThat(result.isSuccess()).isTrue();
        verify(embeddingService).generateEmbedding("What is REST? Representational State Transfer", EmbeddingType.DOCUMENT);
        verify(knowledgeRepository).save(entry);
        assertThat(entry.hasEmbedding()).isTrue();
    }

    @Test
    void testCreateKnowledgeEntry_WithEmbeddingFailure_GracefulFallback() {
        // Given
        CreateKnowledgeEntryRequest request = new CreateKnowledgeEntryRequest(
            "What is REST?",
            "Representational State Transfer",
            "general",
            null
        );

        KnowledgeEntry entry = new KnowledgeEntry(
            tenantId,
            request.question(),
            request.answer(),
            KnowledgeCategory.of(request.category())
        );

        when(knowledgeMapper.toEntity(request, tenantId)).thenReturn(entry);
        when(embeddingService.generateEmbedding(anyString(), any(EmbeddingType.class))).thenReturn(Result.failure("API error"));
        when(knowledgeRepository.save(any(KnowledgeEntry.class))).thenReturn(entry);

        // When
        Result<KnowledgeEntry> result = service.createKnowledgeEntry(tenantId, request);

        // Then
        assertThat(result.isSuccess()).isTrue();
        verify(knowledgeRepository).save(entry);
        assertThat(entry.hasEmbedding()).isFalse();
    }

    @Test
    void testUpdateKnowledgeEntry_ContentChanged_RegeneratesEmbedding() {
        // Given
        UUID entryId = UUID.randomUUID();
        KnowledgeEntry entry = new KnowledgeEntry(
            tenantId,
            "Old question?",
            "Old answer",
            KnowledgeCategory.of("general")
        );

        UpdateKnowledgeEntryRequest request = new UpdateKnowledgeEntryRequest(
            "New question?",
            "New answer",
            "general",
            null
        );

        Embedding embedding = createTestEmbedding();

        when(knowledgeRepository.findById(entryId)).thenReturn(Optional.of(entry));
        doAnswer(invocation -> {
            KnowledgeEntry e = invocation.getArgument(1);
            e.updateQuestion(request.question());
            e.updateAnswer(request.answer());
            return null;
        }).when(knowledgeMapper).updateEntityFromRequest(request, entry);
        when(embeddingService.generateEmbedding(anyString(), any(EmbeddingType.class))).thenReturn(Result.success(embedding));
        when(knowledgeRepository.save(any(KnowledgeEntry.class))).thenReturn(entry);

        // When
        Result<KnowledgeEntry> result = service.updateKnowledgeEntry(tenantId, entryId, request);

        // Then
        assertThat(result.isSuccess()).isTrue();
        verify(embeddingService).generateEmbedding("New question? New answer", EmbeddingType.DOCUMENT);
        verify(knowledgeRepository).save(entry);
    }

    @Test
    void testUpdateKnowledgeEntry_ContentUnchanged_SkipsEmbedding() {
        // Given
        UUID entryId = UUID.randomUUID();
        KnowledgeEntry entry = new KnowledgeEntry(
            tenantId,
            "Same question?",
            "Same answer",
            KnowledgeCategory.of("general")
        );

        UpdateKnowledgeEntryRequest request = new UpdateKnowledgeEntryRequest(
            "Same question?",
            "Same answer",
            "technical",
            null
        );

        when(knowledgeRepository.findById(entryId)).thenReturn(Optional.of(entry));
        doAnswer(invocation -> {
            KnowledgeEntry e = invocation.getArgument(1);
            e.updateCategory(KnowledgeCategory.of(request.category()));
            return null;
        }).when(knowledgeMapper).updateEntityFromRequest(request, entry);
        when(knowledgeRepository.save(any(KnowledgeEntry.class))).thenReturn(entry);

        // When
        Result<KnowledgeEntry> result = service.updateKnowledgeEntry(tenantId, entryId, request);

        // Then
        assertThat(result.isSuccess()).isTrue();
        verify(embeddingService, never()).generateEmbedding(anyString(), any(EmbeddingType.class));
        verify(knowledgeRepository).save(entry);
    }

    @Test
    void testUpdateKnowledgeEntry_OnlyCategoryChanged_SkipsEmbedding() {
        // Given
        UUID entryId = UUID.randomUUID();
        KnowledgeEntry entry = new KnowledgeEntry(
            tenantId,
            "Question?",
            "Answer",
            KnowledgeCategory.of("general")
        );

        UpdateKnowledgeEntryRequest request = new UpdateKnowledgeEntryRequest(
            null,
            null,
            "technical",
            null
        );

        when(knowledgeRepository.findById(entryId)).thenReturn(Optional.of(entry));
        doAnswer(invocation -> {
            KnowledgeEntry e = invocation.getArgument(1);
            if (request.category() != null) {
                e.updateCategory(KnowledgeCategory.of(request.category()));
            }
            return null;
        }).when(knowledgeMapper).updateEntityFromRequest(request, entry);
        when(knowledgeRepository.save(any(KnowledgeEntry.class))).thenReturn(entry);

        // When
        Result<KnowledgeEntry> result = service.updateKnowledgeEntry(tenantId, entryId, request);

        // Then
        assertThat(result.isSuccess()).isTrue();
        verify(embeddingService, never()).generateEmbedding(anyString(), any(EmbeddingType.class));
        verify(knowledgeRepository).save(entry);
    }

    @Test
    void testUpdateKnowledgeEntry_ContentChangedDetectedFromRequest_EvenIfMapperDoesNothing() {
        // Given
        UUID entryId = UUID.randomUUID();
        KnowledgeEntry entry = new KnowledgeEntry(
            tenantId,
            "Old question?",
            "Old answer",
            KnowledgeCategory.of("general")
        );
        UpdateKnowledgeEntryRequest request = new UpdateKnowledgeEntryRequest(
            "New question?",   // different from entity
            null,
            null,
            null
        );
        Embedding embedding = createTestEmbedding();

        when(knowledgeRepository.findById(entryId)).thenReturn(Optional.of(entry));
        // Mapper intentionally does nothing — simulates a mapper bug or change
        doNothing().when(knowledgeMapper).updateEntityFromRequest(request, entry);
        when(embeddingService.generateEmbedding(anyString(), any(EmbeddingType.class)))
                .thenReturn(Result.success(embedding));
        when(knowledgeRepository.save(any(KnowledgeEntry.class))).thenReturn(entry);

        // When
        Result<KnowledgeEntry> result = service.updateKnowledgeEntry(tenantId, entryId, request);

        // Then — embedding regenerated because REQUEST had new question, regardless of mapper
        assertThat(result.isSuccess()).isTrue();
        verify(embeddingService).generateEmbedding(anyString(), any(EmbeddingType.class));
    }

    @Test
    void testUpdateKnowledgeEntry_EmbeddingFailure_KeepsOldEmbedding() {
        // Given
        UUID entryId = UUID.randomUUID();
        KnowledgeEntry entry = new KnowledgeEntry(
            tenantId,
            "Old question?",
            "Old answer",
            KnowledgeCategory.of("general")
        );
        entry.setEmbedding(createTestEmbedding(), "test-model");

        UpdateKnowledgeEntryRequest request = new UpdateKnowledgeEntryRequest(
            "New question?",
            null,
            null,
            null
        );

        when(knowledgeRepository.findById(entryId)).thenReturn(Optional.of(entry));
        doAnswer(invocation -> {
            KnowledgeEntry e = invocation.getArgument(1);
            e.updateQuestion(request.question());
            return null;
        }).when(knowledgeMapper).updateEntityFromRequest(request, entry);
        when(embeddingService.generateEmbedding(anyString(), any(EmbeddingType.class))).thenReturn(Result.failure("API error"));
        when(knowledgeRepository.save(any(KnowledgeEntry.class))).thenReturn(entry);

        // When
        Result<KnowledgeEntry> result = service.updateKnowledgeEntry(tenantId, entryId, request);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(entry.hasEmbedding()).isTrue(); // Old embedding kept
        verify(knowledgeRepository).save(entry);
    }

    @Test
    void testBulkImport_BatchEmbeddingSuccess() {
        // Given
        List<CreateKnowledgeEntryRequest> entries = Arrays.asList(
            new CreateKnowledgeEntryRequest("Question 1?", "Answer 1", "general", null),
            new CreateKnowledgeEntryRequest("Question 2?", "Answer 2", "general", null),
            new CreateKnowledgeEntryRequest("Question 3?", "Answer 3", "general", null)
        );
        BulkImportRequest request = new BulkImportRequest(entries);

        KnowledgeEntry entry1 = new KnowledgeEntry(tenantId, "Question 1?", "Answer 1", KnowledgeCategory.of("general"));
        KnowledgeEntry entry2 = new KnowledgeEntry(tenantId, "Question 2?", "Answer 2", KnowledgeCategory.of("general"));
        KnowledgeEntry entry3 = new KnowledgeEntry(tenantId, "Question 3?", "Answer 3", KnowledgeCategory.of("general"));

        when(knowledgeMapper.toEntity(entries.get(0), tenantId)).thenReturn(entry1);
        when(knowledgeMapper.toEntity(entries.get(1), tenantId)).thenReturn(entry2);
        when(knowledgeMapper.toEntity(entries.get(2), tenantId)).thenReturn(entry3);

        Embedding[] embeddings = new Embedding[] {
            createTestEmbedding(), createTestEmbedding(), createTestEmbedding()
        };
        when(embeddingService.generateEmbeddings(any(String[].class), any(EmbeddingType.class))).thenReturn(Result.success(embeddings));
        when(knowledgeRepository.save(any(KnowledgeEntry.class))).thenAnswer(i -> i.getArgument(0));

        // When
        BulkImportResponse response = service.bulkImport(tenantId, request);

        // Then
        assertThat(response.successCount()).isEqualTo(3);
        assertThat(response.failureCount()).isEqualTo(0);
        verify(embeddingService, times(1)).generateEmbeddings(any(String[].class), any(EmbeddingType.class));
        verify(knowledgeRepository, times(3)).save(any(KnowledgeEntry.class));
    }

    @Test
    void testBulkImport_BatchFailure_FallbackToIndividual() {
        // Given
        List<CreateKnowledgeEntryRequest> entries = Arrays.asList(
            new CreateKnowledgeEntryRequest("Question 1?", "Answer 1", "general", null),
            new CreateKnowledgeEntryRequest("Question 2?", "Answer 2", "general", null)
        );
        BulkImportRequest request = new BulkImportRequest(entries);

        KnowledgeEntry entry1 = new KnowledgeEntry(tenantId, "Question 1?", "Answer 1", KnowledgeCategory.of("general"));
        KnowledgeEntry entry2 = new KnowledgeEntry(tenantId, "Question 2?", "Answer 2", KnowledgeCategory.of("general"));

        when(knowledgeMapper.toEntity(entries.get(0), tenantId)).thenReturn(entry1);
        when(knowledgeMapper.toEntity(entries.get(1), tenantId)).thenReturn(entry2);

        when(embeddingService.generateEmbeddings(any(String[].class), any(EmbeddingType.class))).thenReturn(Result.failure("Batch failed"));
        when(embeddingService.generateEmbedding(anyString(), any(EmbeddingType.class))).thenReturn(Result.success(createTestEmbedding()));
        when(knowledgeRepository.save(any(KnowledgeEntry.class))).thenAnswer(i -> i.getArgument(0));

        // When
        BulkImportResponse response = service.bulkImport(tenantId, request);

        // Then
        assertThat(response.successCount()).isEqualTo(2);
        verify(embeddingService).generateEmbeddings(any(String[].class), any(EmbeddingType.class));
        verify(embeddingService, times(2)).generateEmbedding(anyString(), any(EmbeddingType.class));
        verify(knowledgeRepository, times(2)).save(any(KnowledgeEntry.class));
    }

    @Test
    void testBulkImport_IndividualFallbackPartialFailure() {
        // Given
        List<CreateKnowledgeEntryRequest> entries = Arrays.asList(
            new CreateKnowledgeEntryRequest("Question 1?", "Answer 1", "general", null),
            new CreateKnowledgeEntryRequest("Question 2?", "Answer 2", "general", null),
            new CreateKnowledgeEntryRequest("Question 3?", "Answer 3", "general", null)
        );
        BulkImportRequest request = new BulkImportRequest(entries);

        KnowledgeEntry entry1 = new KnowledgeEntry(tenantId, "Question 1?", "Answer 1", KnowledgeCategory.of("general"));
        KnowledgeEntry entry2 = new KnowledgeEntry(tenantId, "Question 2?", "Answer 2", KnowledgeCategory.of("general"));
        KnowledgeEntry entry3 = new KnowledgeEntry(tenantId, "Question 3?", "Answer 3", KnowledgeCategory.of("general"));

        when(knowledgeMapper.toEntity(entries.get(0), tenantId)).thenReturn(entry1);
        when(knowledgeMapper.toEntity(entries.get(1), tenantId)).thenReturn(entry2);
        when(knowledgeMapper.toEntity(entries.get(2), tenantId)).thenReturn(entry3);

        when(embeddingService.generateEmbeddings(any(String[].class), any(EmbeddingType.class))).thenReturn(Result.failure("Batch failed"));
        when(embeddingService.generateEmbedding(anyString(), any(EmbeddingType.class)))
            .thenReturn(Result.success(createTestEmbedding()))
            .thenReturn(Result.failure("Failed"))
            .thenReturn(Result.failure("Failed"));
        when(knowledgeRepository.save(any(KnowledgeEntry.class))).thenAnswer(i -> i.getArgument(0));

        // When
        BulkImportResponse response = service.bulkImport(tenantId, request);

        // Then
        assertThat(response.successCount()).isEqualTo(1);
        assertThat(response.failureCount()).isEqualTo(2);
        assertThat(entry1.hasEmbedding()).isTrue();
        assertThat(entry2.hasEmbedding()).isFalse();
        assertThat(entry3.hasEmbedding()).isFalse();
        // 2 embedding failures should be recorded in errors; those entries are not saved
        assertThat(response.errors()).hasSize(2);
        assertThat(response.errors()).extracting(BulkImportResponse.ImportError::errorMessage)
                .allMatch(msg -> msg.startsWith("Embedding generation failed:"));
        verify(knowledgeRepository, times(1)).save(any(KnowledgeEntry.class));
    }

    @Test
    void testBulkImport_EmptyList() {
        // Given
        BulkImportRequest request = new BulkImportRequest(List.of());

        // When
        BulkImportResponse response = service.bulkImport(tenantId, request);

        // Then
        assertThat(response.successCount()).isEqualTo(0);
        assertThat(response.failureCount()).isEqualTo(0);
        verify(embeddingService, never()).generateEmbedding(anyString(), any(EmbeddingType.class));
        verify(embeddingService, never()).generateEmbeddings(any(String[].class), any(EmbeddingType.class));
        verify(knowledgeRepository, never()).save(any(KnowledgeEntry.class));
    }

    @Test
    void testBulkImportRequest_ShouldRejectMoreThan100Entries() {
        // Given: 101 entries (one over limit)
        List<CreateKnowledgeEntryRequest> entries = IntStream.range(0, 101)
                .mapToObj(i -> new CreateKnowledgeEntryRequest("Q" + i + "?", "A" + i, "general", null))
                .collect(Collectors.toList());
        BulkImportRequest request = new BulkImportRequest(entries);

        // When: validate via Bean Validation
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();
            Set<ConstraintViolation<BulkImportRequest>> violations = validator.validate(request);

            // Then: exactly one size violation on 'entries'
            Set<ConstraintViolation<BulkImportRequest>> sizeViolations = violations.stream()
                    .filter(v -> v.getPropertyPath().toString().equals("entries"))
                    .filter(v -> v.getMessage().equals("Entries list must not exceed 100 items"))
                    .collect(Collectors.toSet());
            assertThat(sizeViolations).hasSize(1);
        }
    }

    @Test
    void testBulkImportRequest_ShouldAcceptExactly100Entries() {
        // Given: exactly 100 entries (at the limit)
        List<CreateKnowledgeEntryRequest> entries = IntStream.range(0, 100)
                .mapToObj(i -> new CreateKnowledgeEntryRequest("Q" + i + "?", "A" + i, "general", null))
                .collect(Collectors.toList());
        BulkImportRequest request = new BulkImportRequest(entries);

        // When: validate via Bean Validation
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();
            Set<ConstraintViolation<BulkImportRequest>> violations = validator.validate(request);

            // Then: no size violation on 'entries'
            Set<ConstraintViolation<BulkImportRequest>> sizeViolations = violations.stream()
                    .filter(v -> v.getPropertyPath().toString().equals("entries"))
                    .filter(v -> v.getMessage().equals("Entries list must not exceed 100 items"))
                    .collect(Collectors.toSet());
            assertThat(sizeViolations).isEmpty();
        }
    }

    @Test
    void testCreateKnowledgeEntry_RateLimited_SkipsEmbedding() {
        // Given
        TenantEmbeddingRateLimiter rateLimiter = mock(TenantEmbeddingRateLimiter.class);
        when(rateLimiter.tryConsume(any(UUID.class), eq(1L))).thenReturn(false);

        KnowledgeManagementService rateLimitedService = new KnowledgeManagementService(
            knowledgeRepository, knowledgeMapper, embeddingService, Optional.of(rateLimiter)
        );

        CreateKnowledgeEntryRequest request = new CreateKnowledgeEntryRequest(
            "What is REST?",
            "Representational State Transfer",
            "general",
            null
        );

        KnowledgeEntry entry = new KnowledgeEntry(
            tenantId,
            request.question(),
            request.answer(),
            KnowledgeCategory.of(request.category())
        );

        when(knowledgeMapper.toEntity(request, tenantId)).thenReturn(entry);
        when(knowledgeRepository.save(any(KnowledgeEntry.class))).thenReturn(entry);

        // When
        Result<KnowledgeEntry> result = rateLimitedService.createKnowledgeEntry(tenantId, request);

        // Then
        assertThat(result.isSuccess()).isTrue();
        verify(embeddingService, never()).generateEmbedding(anyString(), any(EmbeddingType.class));
        verify(knowledgeRepository).save(entry);
        assertThat(entry.hasEmbedding()).isFalse();
    }

    @Test
    void testBulkImport_RateLimited_SkipsAllEmbeddings() {
        // Given
        TenantEmbeddingRateLimiter rateLimiter = mock(TenantEmbeddingRateLimiter.class);
        when(rateLimiter.tryConsume(any(UUID.class), anyLong())).thenReturn(false);

        KnowledgeManagementService rateLimitedService = new KnowledgeManagementService(
            knowledgeRepository, knowledgeMapper, embeddingService, Optional.of(rateLimiter)
        );

        List<CreateKnowledgeEntryRequest> entries = Arrays.asList(
            new CreateKnowledgeEntryRequest("Question 1?", "Answer 1", "general", null),
            new CreateKnowledgeEntryRequest("Question 2?", "Answer 2", "general", null)
        );
        BulkImportRequest request = new BulkImportRequest(entries);

        KnowledgeEntry entry1 = new KnowledgeEntry(tenantId, "Question 1?", "Answer 1", KnowledgeCategory.of("general"));
        KnowledgeEntry entry2 = new KnowledgeEntry(tenantId, "Question 2?", "Answer 2", KnowledgeCategory.of("general"));

        when(knowledgeMapper.toEntity(entries.get(0), tenantId)).thenReturn(entry1);
        when(knowledgeMapper.toEntity(entries.get(1), tenantId)).thenReturn(entry2);
        when(knowledgeRepository.save(any(KnowledgeEntry.class))).thenAnswer(i -> i.getArgument(0));

        // When
        BulkImportResponse response = rateLimitedService.bulkImport(tenantId, request);

        // Then
        assertThat(response.successCount()).isEqualTo(2);
        verify(embeddingService, never()).generateEmbeddings(any(String[].class), any(EmbeddingType.class));
        verify(embeddingService, never()).generateEmbedding(anyString(), any(EmbeddingType.class));
        assertThat(entry1.hasEmbedding()).isFalse();
        assertThat(entry2.hasEmbedding()).isFalse();
    }

    private Embedding createTestEmbedding() {
        float[] vector = new float[1536];
        Arrays.fill(vector, 0.1f);
        return Embedding.ofUnsafe(vector);
    }
}
