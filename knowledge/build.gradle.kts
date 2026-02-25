dependencies {
    // Module dependencies
    implementation(project(":domain-core"))
    implementation(project(":tenant"))

    // Spring starters
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-validation")

    // Jackson for JSON validation
    implementation("com.fasterxml.jackson.core:jackson-databind")

    // Configuration properties support
    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor")

    // MapStruct for DTO mapping
    implementation("org.mapstruct:mapstruct:1.6.3")
    annotationProcessor("org.mapstruct:mapstruct-processor:1.6.3")

    // pgvector support
    implementation("org.hibernate.orm:hibernate-vector")

    // HTTP connection pooling
    implementation("org.apache.httpcomponents.client5:httpclient5:5.2.1")

    // Rate limiting
    implementation("com.bucket4j:bucket4j_jdk17-core:8.16.1")

    // In-memory cache with TTL eviction (for rate limiter bucket cleanup)
    implementation("com.github.ben-manes.caffeine:caffeine")

    // Testing
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-test-autoconfigure")
    testImplementation("org.springframework.boot:spring-boot-starter-flyway")

    testImplementation(platform("org.testcontainers:testcontainers-bom:2.0.3"))
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")

    testImplementation("org.assertj:assertj-core")
    testRuntimeOnly("org.flywaydb:flyway-database-postgresql")
    runtimeOnly("org.postgresql:postgresql")
}
