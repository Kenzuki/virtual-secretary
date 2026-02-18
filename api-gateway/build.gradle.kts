plugins {
    id("org.springframework.boot")  // Only api-gateway has Spring Boot plugin!
}

dependencies {
    // All module dependencies
    implementation(project(":domain-core"))
    implementation(project(":tenant"))
    implementation(project(":telephony"))
    implementation(project(":conversation"))
    implementation(project(":booking"))
    implementation(project(":knowledge"))
    implementation(project(":integration"))

    // Spring Boot starters
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-websocket")

    // Micrometer Prometheus for metrics export (Etap 10.3)
    implementation("io.micrometer:micrometer-registry-prometheus")

    // Database
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    runtimeOnly("org.postgresql:postgresql")
    implementation("org.flywaydb:flyway-database-postgresql")

    // Redis
    implementation("org.springframework.boot:spring-boot-starter-data-redis")

    // Structured logging
    implementation("net.logstash.logback:logstash-logback-encoder:8.0")

    // Security
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.owasp.encoder:encoder:1.2.3")
    implementation("com.bucket4j:bucket4j_jdk17-core:8.16.1")

    // Twilio SDK (needed for controller TwiML generation)
    implementation("com.twilio.sdk:twilio:11.3.2")

    // Testing
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.security:spring-security-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")

    // E2E Testing (Etap 14.3)
    testImplementation("io.rest-assured:rest-assured:6.0.0")
    testImplementation("org.wiremock:wiremock-standalone:3.13.2")
    testImplementation("com.h2database:h2")

    testImplementation(platform("org.testcontainers:testcontainers-bom:2.0.3"))
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("com.redis:testcontainers-redis")
}
