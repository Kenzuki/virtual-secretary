package com.worksphere.secretary.conversation.domain.action.impl;

import com.worksphere.secretary.conversation.domain.action.ActionContext;
import com.worksphere.secretary.conversation.domain.action.ActionResult;
import com.worksphere.secretary.conversation.domain.model.*;
import com.worksphere.secretary.domain.common.TenantId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class TransferHumanActionTest {

    private TransferHumanAction action;
    private ActionContext context;
    private TenantId tenantId;
    private Conversation conversation;

    @BeforeEach
    void setUp() {
        action = new TransferHumanAction();

        tenantId = new TenantId(UUID.randomUUID());
        conversation = Conversation.start(tenantId.value(), CallerId.of("+1234567890"));
        Intent intent = Intent.of(IntentType.ESCALATE);
        ConversationSlot slots = ConversationSlot.empty();

        context = new ActionContext(tenantId, conversation, intent, slots);
    }

    @Test
    void shouldHaveCorrectName() {
        // Then
        assertThat(action.getName()).isEqualTo("TRANSFER_HUMAN");
    }

    @Test
    void shouldExecuteSuccessfully() {
        // When
        ActionResult<Void> result = action.execute(context);

        // Then
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData()).isEmpty();
    }

    @Test
    void shouldIncludeTenantIdInMetadata() {
        // When
        ActionResult<Void> result = action.execute(context);

        // Then
        assertThat(result.hasMetadata("tenantId")).isTrue();
        assertThat(result.getMetadata("tenantId")).isEqualTo(tenantId.value());
    }

    @Test
    void shouldIncludeConversationIdInMetadata() {
        // When
        ActionResult<Void> result = action.execute(context);

        // Then
        assertThat(result.hasMetadata("conversationId")).isTrue();
        assertThat(result.getMetadata("conversationId")).isEqualTo(conversation.getId());
    }

    @Test
    void shouldIncludeIntentInMetadata() {
        // When
        ActionResult<Void> result = action.execute(context);

        // Then
        assertThat(result.hasMetadata("intent")).isTrue();
        assertThat(result.getMetadata("intent")).isEqualTo(IntentType.ESCALATE.name());
    }

    @Test
    void shouldIncludeReasonInMetadata() {
        // When
        ActionResult<Void> result = action.execute(context);

        // Then
        assertThat(result.hasMetadata("reason")).isTrue();
        String reason = (String) result.getMetadata("reason");
        assertThat(reason).isNotBlank();
    }

    @Test
    void shouldIncludeCollectedSlotsInMetadataWhenPresent() {
        // Given
        ConversationSlot slots = ConversationSlot.of(java.util.Map.of(
            "customer_name", "John Doe",
            "customer_phone", "+1234567890"
        ));
        ActionContext contextWithSlots = new ActionContext(
            tenantId,
            conversation,
            Intent.of(IntentType.ESCALATE),
            slots
        );

        // When
        ActionResult<Void> result = action.execute(contextWithSlots);

        // Then
        assertThat(result.hasMetadata("collectedSlots")).isTrue();
    }

    @Test
    void shouldNotIncludeSlotsInMetadataWhenEmpty() {
        // When
        ActionResult<Void> result = action.execute(context);

        // Then
        assertThat(result.hasMetadata("collectedSlots")).isFalse();
    }

    @Test
    void shouldAlwaysBeExecutable() {
        // When & Then
        assertThat(action.canExecute(context)).isTrue();
    }

    @Test
    void shouldHaveDescription() {
        // When
        String description = action.getDescription();

        // Then
        assertThat(description).isNotBlank();
        assertThat(description).contains("human");
    }
}
