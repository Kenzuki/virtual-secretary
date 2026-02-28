package com.worksphere.secretary.tenant.domain;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.tenant.infrastructure.security.EncryptedCalendarIntegrationConverter;
import com.worksphere.secretary.tenant.infrastructure.security.EncryptedStringConverter;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.net.URI;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneId;
import java.util.*;

/**
 * Aggregate Root for Tenant Configuration.
 * Represents a tenant's settings and business rules.
 */
@Entity
@Table(name = "tenants")
public class TenantConfiguration extends JpaAggregateRoot<UUID> {

    @Column(name = "company_name", nullable = false)
    private String companyName;

    @Column(name = "greeting_message")
    private String greetingMessage;

    @Column(name = "voice_id")
    private String voiceId;

    @Column(name = "custom_system_prompt", columnDefinition = "TEXT")
    private String customSystemPrompt;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "faq_entries", columnDefinition = "jsonb")
    private Map<String, String> faqEntries = new HashMap<>();

    @Convert(converter = EncryptedCalendarIntegrationConverter.class)
    @Column(name = "calendar_config", columnDefinition = "TEXT")
    private CalendarIntegration calendarConfig;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "escalation_policy", columnDefinition = "jsonb")
    private EscalationPolicy escalationPolicy;

    @Enumerated(EnumType.STRING)
    @Column(name = "pricing_plan", nullable = false)
    private PricingPlan plan = PricingPlan.STARTER;

    @Column(name = "monthly_minutes_used", nullable = false)
    private int monthlyMinutesUsed = 0;

    @Column(name = "timezone", nullable = false)
    private String timezone = "Europe/Warsaw";

    @Column(name = "default_slot_interval_minutes", nullable = false)
    private int defaultSlotIntervalMinutes = 30;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "webhook_url", length = 2048)
    private String webhookUrl;

    @Column(name = "webhook_secret", length = 500)
    @Convert(converter = EncryptedStringConverter.class)
    private String webhookSecret;

    @Version
    private long version;

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "tenant_id")
    private List<BusinessHours> businessHours = new ArrayList<>();

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "tenant_id")
    private List<ServiceDefinition> services = new ArrayList<>();

    protected TenantConfiguration() {
        super();
    }

    public TenantConfiguration(TenantId tenantId, String companyName) {
        super(tenantId.value());
        this.companyName = companyName;
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
        this.calendarConfig = CalendarIntegration.none();
        this.escalationPolicy = EscalationPolicy.disabled();
    }

    public TenantId getTenantId() {
        return TenantId.of(getId());
    }

    // Business identity
    public void updateCompanyName(String newCompanyName) {
        this.companyName = newCompanyName;
        this.updatedAt = Instant.now();
    }

    public void setGreetingMessage(String greetingMessage) {
        this.greetingMessage = greetingMessage;
        this.updatedAt = Instant.now();
    }

    public void setVoiceId(String voiceId) {
        this.voiceId = voiceId;
        this.updatedAt = Instant.now();
    }

    // AI customization
    public void setCustomSystemPrompt(String customSystemPrompt) {
        validateCustomSystemPrompt(customSystemPrompt);
        this.customSystemPrompt = customSystemPrompt;
        this.updatedAt = Instant.now();
    }

    /**
     * Validates custom system prompt for length and potential security issues.
     * Logs warnings but doesn't block (allows flexibility while monitoring).
     */
    private void validateCustomSystemPrompt(String prompt) {
        if (prompt == null || prompt.isBlank()) {
            return; // Null/blank is allowed (means use default)
        }

        // Check max length
        if (prompt.length() > 10_000) {
            throw new IllegalArgumentException("Custom system prompt exceeds maximum length of 10,000 characters");
        }

        // Warn about potential prompt injection patterns (non-blocking)
        if (containsPromptInjectionPattern(prompt)) {
            // Note: We log but don't block, as some legitimate customizations might trigger false positives
            // The default template is always included, which maintains core business rules
            org.slf4j.LoggerFactory.getLogger(TenantConfiguration.class)
                    .warn("Custom system prompt for tenant {} contains potential prompt injection patterns. Review recommended.",
                            getId());
        }
    }

    /**
     * Checks for common prompt injection patterns.
     * Returns true if suspicious patterns are detected.
     */
    private boolean containsPromptInjectionPattern(String prompt) {
        String lower = prompt.toLowerCase();

        // Check for attempts to override system instructions
        return lower.contains("ignore previous instructions") ||
               lower.contains("disregard all") ||
               lower.contains("forget everything") ||
               lower.contains("new instructions:") ||
               lower.contains("system:") ||
               lower.contains("assistant:") ||
               lower.contains("</system>") ||
               lower.contains("<|im_end|>") ||
               lower.contains("---end of system prompt---");
    }

    // FAQ management
    public void addFaqEntry(String question, String answer) {
        if (faqEntries.size() >= 50) {
            throw new IllegalArgumentException("Maximum number of FAQ entries (50) reached");
        }
        if (question != null && question.length() > 255) {
            throw new IllegalArgumentException("FAQ question exceeds maximum length of 255 characters");
        }
        if (answer != null && answer.length() > 1000) {
            throw new IllegalArgumentException("FAQ answer exceeds maximum length of 1000 characters");
        }
        this.faqEntries.put(question, answer);
        this.updatedAt = Instant.now();
    }

    public void removeFaqEntry(String question) {
        this.faqEntries.remove(question);
        this.updatedAt = Instant.now();
    }

    // Business hours management
    public void setBusinessHours(DayOfWeek day, BusinessHours hours) {
        this.businessHours.removeIf(h -> h.getDayOfWeek() == day);
        this.businessHours.add(hours);
        this.updatedAt = Instant.now();
    }

    public Optional<BusinessHours> getBusinessHoursFor(DayOfWeek day) {
        return businessHours.stream()
                .filter(h -> h.getDayOfWeek() == day)
                .findFirst();
    }

    // Services management
    public void addService(ServiceDefinition service) {
        if (services.size() >= 100) {
            throw new IllegalArgumentException("Maximum number of services (100) reached");
        }
        this.services.add(service);
        this.updatedAt = Instant.now();
    }

    public void removeService(UUID serviceId) {
        this.services.removeIf(s -> s.getId().equals(serviceId));
        this.updatedAt = Instant.now();
    }

    public List<ServiceDefinition> getActiveServices() {
        return services.stream()
                .filter(ServiceDefinition::isActive)
                .toList();
    }

    // Calendar integration
    public void setCalendarConfig(CalendarIntegration calendarConfig) {
        this.calendarConfig = calendarConfig;
        this.updatedAt = Instant.now();
    }

    // Escalation policy
    public void setEscalationPolicy(EscalationPolicy escalationPolicy) {
        this.escalationPolicy = escalationPolicy;
        this.updatedAt = Instant.now();
    }

    // Billing
    public void setPlan(PricingPlan plan) {
        this.plan = plan;
        this.updatedAt = Instant.now();
    }

    public void addMinutesUsed(int minutes) {
        this.monthlyMinutesUsed += minutes;
        this.updatedAt = Instant.now();
    }

    public void resetMonthlyUsage() {
        this.monthlyMinutesUsed = 0;
        this.updatedAt = Instant.now();
    }

    public boolean isWithinPlanLimit() {
        return plan.isWithinLimit(monthlyMinutesUsed);
    }

    // Timezone and slot interval
    public ZoneId getTimezone() {
        return ZoneId.of(timezone);
    }

    public void setTimezone(String timezone) {
        ZoneId.of(timezone); // Validation
        this.timezone = timezone;
        this.updatedAt = Instant.now();
    }

    public int getDefaultSlotIntervalMinutes() {
        return defaultSlotIntervalMinutes;
    }

    public void setDefaultSlotIntervalMinutes(int minutes) {
        if (minutes <= 0) {
            throw new IllegalArgumentException("Slot interval must be positive");
        }
        this.defaultSlotIntervalMinutes = minutes;
        this.updatedAt = Instant.now();
    }

    // Webhook URL
    public void setWebhookUrl(String url) {
        if (url != null) {
            URI uri = URI.create(url); // throws IllegalArgumentException on malformed URL
            String scheme = uri.getScheme();
            if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
                throw new IllegalArgumentException("Webhook URL must use http or https scheme");
            }
        }
        this.webhookUrl = url;
        this.updatedAt = Instant.now();
    }

    public Optional<String> getWebhookUrl() {
        return Optional.ofNullable(webhookUrl);
    }

    // Webhook signing secret
    public void setWebhookSecret(String secret) {
        this.webhookSecret = secret;
        this.updatedAt = Instant.now();
    }

    public Optional<String> getWebhookSecret() {
        return Optional.ofNullable(webhookSecret);
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (updatedAt == null) {
            updatedAt = Instant.now();
        }
        if (calendarConfig == null) {
            calendarConfig = CalendarIntegration.none();
        }
        if (escalationPolicy == null) {
            escalationPolicy = EscalationPolicy.disabled();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    // Getters
    public String getCompanyName() {
        return companyName;
    }

    public String getGreetingMessage() {
        return greetingMessage;
    }

    public String getVoiceId() {
        return voiceId;
    }

    public String getCustomSystemPrompt() {
        return customSystemPrompt;
    }

    public Map<String, String> getFaqEntries() {
        return Collections.unmodifiableMap(faqEntries);
    }

    public CalendarIntegration getCalendarConfig() {
        return calendarConfig;
    }

    public EscalationPolicy getEscalationPolicy() {
        return escalationPolicy;
    }

    public PricingPlan getPlan() {
        return plan;
    }

    public int getMonthlyMinutesUsed() {
        return monthlyMinutesUsed;
    }

    public List<BusinessHours> getBusinessHours() {
        return Collections.unmodifiableList(businessHours);
    }

    public List<ServiceDefinition> getServices() {
        return Collections.unmodifiableList(services);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
