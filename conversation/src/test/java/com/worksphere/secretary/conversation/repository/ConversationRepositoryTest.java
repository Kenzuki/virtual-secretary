package com.worksphere.secretary.conversation.repository;

import com.worksphere.secretary.conversation.domain.model.CallerId;
import com.worksphere.secretary.conversation.domain.model.Conversation;
import com.worksphere.secretary.conversation.domain.model.ConversationState;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.ActiveProfiles;

import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class ConversationRepositoryTest {

    @Autowired
    private ConversationRepository repository;

    @Test
    void shouldSaveAndFindById() {
        // Given
        Conversation conversation = createConversation(UUID.randomUUID(), "+48123456789");

        // When
        Conversation saved = repository.save(conversation);

        // Then
        assertThat(saved.getId()).isNotNull();
        assertThat(repository.findById(saved.getId())).isPresent();
    }

    @Test
    void shouldFindByIdAndTenantId() {
        // Given
        UUID tenantId = UUID.randomUUID();
        Conversation conversation = createConversation(tenantId, "+48100000001");
        Conversation saved = repository.save(conversation);

        // When
        Optional<Conversation> found = repository.findByIdAndTenantId(saved.getId(), tenantId);

        // Then
        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo(saved.getId());
    }

    @Test
    void shouldEnforceTenantIsolation() {
        // Given
        UUID tenantId1 = UUID.randomUUID();
        UUID tenantId2 = UUID.randomUUID();
        Conversation conversation = createConversation(tenantId1, "+48100000002");
        Conversation saved = repository.save(conversation);

        // When
        Optional<Conversation> found = repository.findByIdAndTenantId(saved.getId(), tenantId2);

        // Then
        assertThat(found).isEmpty();
    }

    @Test
    void shouldFindActiveConversations() {
        // Given
        UUID tenantId = UUID.randomUUID();

        Conversation active1 = createConversation(tenantId, "+48100000003");
        Conversation active2 = createConversation(tenantId, "+48100000004");
        active2.transitionTo(ConversationState.INFO_QUERY);

        Conversation ended = createConversation(tenantId, "+48100000005");
        ended.end(); // transitions to GOODBYE

        repository.saveAll(List.of(active1, active2, ended));

        // When
        List<Conversation> activeConversations = repository.findActiveConversations(tenantId, PageRequest.of(0, 50)).getContent();

        // Then
        assertThat(activeConversations).hasSize(2);
        assertThat(activeConversations).allMatch(Conversation::isActive);
    }

    @Test
    void shouldFindByTenantIdAndState() {
        // Given
        UUID tenantId = UUID.randomUUID();

        Conversation greeting = createConversation(tenantId, "+48100000006");
        Conversation infoQuery = createConversation(tenantId, "+48100000007");
        infoQuery.transitionTo(ConversationState.INFO_QUERY);

        repository.saveAll(List.of(greeting, infoQuery));

        // When
        List<Conversation> greetingState = repository.findByTenantIdAndState(tenantId, ConversationState.GREETING);
        List<Conversation> infoQueryState = repository.findByTenantIdAndState(tenantId, ConversationState.INFO_QUERY);

        // Then
        assertThat(greetingState).hasSize(1);
        assertThat(infoQueryState).hasSize(1);
    }

    @Test
    void shouldFindByTenantIdAndCreatedAtBetween() {
        // Given
        UUID tenantId = UUID.randomUUID();
        LocalDateTime now = LocalDateTime.now();

        Conversation conv1 = createConversation(tenantId, "+48100000008");
        Conversation conv2 = createConversation(tenantId, "+48100000009");
        repository.saveAll(List.of(conv1, conv2));

        // When
        List<Conversation> found = repository.findByTenantIdAndCreatedAtBetween(
                tenantId,
                now.minusMinutes(1),
                now.plusMinutes(1)
        );

        // Then
        assertThat(found).hasSize(2);
    }

    @Test
    void shouldCountActiveConversations() {
        // Given
        UUID tenantId = UUID.randomUUID();

        Conversation active1 = createConversation(tenantId, "+48200000001");
        Conversation active2 = createConversation(tenantId, "+48200000002");
        Conversation ended = createConversation(tenantId, "+48200000003");
        ended.end();

        repository.saveAll(List.of(active1, active2, ended));

        // When
        long count = repository.countActiveConversations(tenantId);

        // Then
        assertThat(count).isEqualTo(2);
    }

    @Test
    void shouldReturnZeroActiveCountWhenNoneExist() {
        // Given
        UUID tenantId = UUID.randomUUID();

        // When
        long count = repository.countActiveConversations(tenantId);

        // Then
        assertThat(count).isZero();
    }

    @Test
    void shouldIsolateTenantData() {
        // Given
        UUID tenantA = UUID.randomUUID();
        UUID tenantB = UUID.randomUUID();

        repository.save(createConversation(tenantA, "+48300000001"));
        repository.save(createConversation(tenantA, "+48300000002"));
        repository.save(createConversation(tenantB, "+48300000003"));

        // When
        List<Conversation> tenantAActive = repository.findActiveConversations(tenantA, PageRequest.of(0, 50)).getContent();
        List<Conversation> tenantBActive = repository.findActiveConversations(tenantB, PageRequest.of(0, 50)).getContent();

        // Then
        assertThat(tenantAActive).hasSize(2);
        assertThat(tenantBActive).hasSize(1);
    }

    private Conversation createConversation(UUID tenantId, String phoneNumber) {
        return Conversation.start(tenantId, CallerId.of(phoneNumber));
    }
}
