package com.worksphere.secretary.config;

import com.worksphere.secretary.domain.common.TenantId;
import com.worksphere.secretary.infrastructure.security.ApiKey;
import com.worksphere.secretary.infrastructure.security.ApiKeyHasher;
import com.worksphere.secretary.infrastructure.security.ApiKeyRepository;
import com.worksphere.secretary.tenant.domain.*;
import com.worksphere.secretary.tenant.infrastructure.persistence.TenantRepository;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Sample data seeder for development environment.
 * Loads test data for tenant configurations, services, and business hours.
 */
@Component
@Profile("dev")
public class DevDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);

    private static final String DEMO_API_KEY = "sk_demo_12345";

    private final TenantRepository tenantRepository;
    private final ApiKeyRepository apiKeyRepository;
    private final ApiKeyHasher apiKeyHasher;

    public DevDataSeeder(TenantRepository tenantRepository, ApiKeyRepository apiKeyRepository, ApiKeyHasher apiKeyHasher) {
        this.tenantRepository = tenantRepository;
        this.apiKeyRepository = apiKeyRepository;
        this.apiKeyHasher = apiKeyHasher;
    }

    @Override
    @Transactional
    public void run(String @NonNull ... args) {
        if (tenantRepository.count() > 0) {
            log.info("Database already contains tenant data. Skipping seeding.");
            seedDemoApiKey(UUID.fromString("550e8400-e29b-41d4-a716-446655440001"));
            return;
        }

        log.info("Starting development data seeding...");

        createBeautySalonTenant();
        createDentalClinicTenant();
        createLegalOfficeTenant();

        seedDemoApiKey(UUID.fromString("550e8400-e29b-41d4-a716-446655440001"));

        log.info("Development data seeding completed. Created {} tenants.", tenantRepository.count());
    }

    private void createBeautySalonTenant() {
        // Use a fixed UUID for demo API key sk_demo_12345
        TenantId tenantId = TenantId.of(UUID.fromString("550e8400-e29b-41d4-a716-446655440001"));
        TenantConfiguration salon = new TenantConfiguration(tenantId, "Salon Piękności Afrodyta");

        salon.setGreetingMessage("Dzień dobry! Tu salon piękności Afrodyta. W czym mogę pomóc?");
        salon.setVoiceId("ElevenLabs_voice_id_1");
        salon.setPlan(PricingPlan.BUSINESS);
        salon.setCustomSystemPrompt("Jesteś uprzejmą recepcjonistką w salonie piękności. Mów ciepło i profesjonalnie.");

        // FAQ entries
        salon.addFaqEntry("Jakie są godziny otwarcia?", "Jesteśmy otwarci od poniedziałku do piątku w godzinach 9:00-18:00, w soboty 10:00-15:00. Niedziele mamy zamknięte.");
        salon.addFaqEntry("Czy robicie paznokcie hybrydowe?", "Tak, oferujemy manicure hybrydowy. To jedna z naszych najpopularniejszych usług.");
        salon.addFaqEntry("Jak mogę się umówić?", "Może Pani zarezerwować wizytę telefonicznie lub przez naszą stronę internetową.");

        // Business hours
        addWeekdayHours(salon, tenantId.value(), LocalTime.of(9, 0), LocalTime.of(18, 0));
        salon.setBusinessHours(DayOfWeek.SATURDAY, new BusinessHours(tenantId.value(), DayOfWeek.SATURDAY, LocalTime.of(10, 0), LocalTime.of(15, 0)));
        salon.setBusinessHours(DayOfWeek.SUNDAY, BusinessHours.closed(tenantId.value(), DayOfWeek.SUNDAY));

        // Services
        salon.addService(ServiceDefinition.create(
                tenantId.value(),
                "Strzyżenie damskie",
                "Profesjonalne strzyżenie włosów damskich z modelowaniem",
                45,
                new BigDecimal("80.00")
        ));
        salon.addService(ServiceDefinition.create(
                tenantId.value(),
                "Manicure hybrydowy",
                "Manicure z lakierem hybrydowym",
                60,
                new BigDecimal("120.00")
        ));
        salon.addService(ServiceDefinition.create(
                tenantId.value(),
                "Koloryzacja",
                "Koloryzacja włosów z pielęgnacją",
                120,
                new BigDecimal("250.00")
        ));

        tenantRepository.save(salon);
        log.info("Created tenant: {} (ID: {})", salon.getCompanyName(), salon.getId());
    }

    private void createDentalClinicTenant() {
        TenantId tenantId = TenantId.of(UUID.randomUUID());
        TenantConfiguration clinic = new TenantConfiguration(tenantId, "Klinika Stomatologiczna Dental Care");

        clinic.setGreetingMessage("Dzień dobry, klinika Dental Care. W czym mogę pomóc?");
        clinic.setVoiceId("ElevenLabs_voice_id_2");
        clinic.setPlan(PricingPlan.PRO);
        clinic.setCustomSystemPrompt("Jesteś asystentem w klinice stomatologicznej. Bądź spokojny i budujący zaufanie.");

        // FAQ entries
        clinic.addFaqEntry("Jakie są godziny przyjęć?", "Przyjmujemy pacjentów od poniedziałku do piątku w godzinach 8:00-20:00, w soboty 9:00-14:00.");
        clinic.addFaqEntry("Czy przyjmujecie NFZ?", "Tak, mamy umowę z NFZ. Prowadzimy również leczenie prywatne.");
        clinic.addFaqEntry("Czy jest parking?", "Tak, dla pacjentów dostępny jest bezpłatny parking przed budynkiem.");

        // Business hours
        addWeekdayHours(clinic, tenantId.value(), LocalTime.of(8, 0), LocalTime.of(20, 0));
        clinic.setBusinessHours(DayOfWeek.SATURDAY, new BusinessHours(tenantId.value(), DayOfWeek.SATURDAY, LocalTime.of(9, 0), LocalTime.of(14, 0)));
        clinic.setBusinessHours(DayOfWeek.SUNDAY, BusinessHours.closed(tenantId.value(), DayOfWeek.SUNDAY));

        // Services
        clinic.addService(ServiceDefinition.create(
                tenantId.value(),
                "Konsultacja stomatologiczna",
                "Pierwsza wizyta z badaniem i planem leczenia",
                30,
                new BigDecimal("150.00")
        ));
        clinic.addService(ServiceDefinition.create(
                tenantId.value(),
                "Leczenie kanałowe",
                "Endodoncja - leczenie kanałowe zęba",
                90,
                new BigDecimal("600.00")
        ));
        clinic.addService(ServiceDefinition.create(
                tenantId.value(),
                "Higienizacja",
                "Profesjonalne czyszczenie zębów i usuwanie kamienia",
                45,
                new BigDecimal("200.00")
        ));
        clinic.addService(ServiceDefinition.create(
                tenantId.value(),
                "Wybielanie zębów",
                "Wybielanie metodą nakładkową",
                60,
                new BigDecimal("800.00")
        ));

        tenantRepository.save(clinic);
        log.info("Created tenant: {} (ID: {})", clinic.getCompanyName(), clinic.getId());
    }

    private void createLegalOfficeTenant() {
        TenantId tenantId = TenantId.of(UUID.randomUUID());
        TenantConfiguration legalOffice = new TenantConfiguration(tenantId, "Kancelaria Prawna Kowalski & Wspólnicy");

        legalOffice.setGreetingMessage("Dzień dobry, kancelaria prawna Kowalski & Wspólnicy. Słucham?");
        legalOffice.setVoiceId("ElevenLabs_voice_id_3");
        legalOffice.setPlan(PricingPlan.STARTER);
        legalOffice.setCustomSystemPrompt("Jesteś asystentem w kancelarii prawnej. Mów formalnie i precyzyjnie.");

        // FAQ entries
        legalOffice.addFaqEntry("Jakie sprawy prowadzicie?", "Specjalizujemy się w prawie cywilnym, rodzinnym i gospodarczym. Prowadzimy również reprezentację w sądach.");
        legalOffice.addFaqEntry("Ile kosztuje konsultacja?", "Pierwsza konsultacja kosztuje 300 zł i trwa do godziny.");
        legalOffice.addFaqEntry("Czy można umówić się online?", "Tak, oferujemy również konsultacje zdalne przez videokonferencję.");

        // Business hours - shorter hours for legal office
        addWeekdayHours(legalOffice, tenantId.value(), LocalTime.of(9, 0), LocalTime.of(17, 0));
        legalOffice.setBusinessHours(DayOfWeek.SATURDAY, BusinessHours.closed(tenantId.value(), DayOfWeek.SATURDAY));
        legalOffice.setBusinessHours(DayOfWeek.SUNDAY, BusinessHours.closed(tenantId.value(), DayOfWeek.SUNDAY));

        // Services
        legalOffice.addService(ServiceDefinition.create(
                tenantId.value(),
                "Konsultacja prawna",
                "Pierwsza konsultacja z radcą prawnym",
                60,
                new BigDecimal("300.00")
        ));
        legalOffice.addService(ServiceDefinition.create(
                tenantId.value(),
                "Sporządzenie pozwu",
                "Przygotowanie dokumentacji procesowej",
                90,
                new BigDecimal("500.00")
        ));
        legalOffice.addService(ServiceDefinition.create(
                tenantId.value(),
                "Reprezentacja w sądzie",
                "Reprezentacja klienta w postępowaniu sądowym",
                120
        ));

        tenantRepository.save(legalOffice);
        log.info("Created tenant: {} (ID: {})", legalOffice.getCompanyName(), legalOffice.getId());
    }

    private void seedDemoApiKey(UUID demoTenantId) {
        String hash = apiKeyHasher.hash(DEMO_API_KEY);
        if (apiKeyRepository.findByKeyHash(hash).isEmpty()) {
            apiKeyRepository.save(ApiKey.create(demoTenantId, hash, "Demo API Key", null));
            log.info("Seeded demo API key for tenant {}", demoTenantId);
        }
    }

    private void addWeekdayHours(TenantConfiguration tenant, UUID tenantId, LocalTime openTime, LocalTime closeTime) {
        tenant.setBusinessHours(DayOfWeek.MONDAY, new BusinessHours(tenantId, DayOfWeek.MONDAY, openTime, closeTime));
        tenant.setBusinessHours(DayOfWeek.TUESDAY, new BusinessHours(tenantId, DayOfWeek.TUESDAY, openTime, closeTime));
        tenant.setBusinessHours(DayOfWeek.WEDNESDAY, new BusinessHours(tenantId, DayOfWeek.WEDNESDAY, openTime, closeTime));
        tenant.setBusinessHours(DayOfWeek.THURSDAY, new BusinessHours(tenantId, DayOfWeek.THURSDAY, openTime, closeTime));
        tenant.setBusinessHours(DayOfWeek.FRIDAY, new BusinessHours(tenantId, DayOfWeek.FRIDAY, openTime, closeTime));
    }
}
