dependencies {
    // Module dependencies
    implementation(project(":domain-core"))
    implementation(project(":conversation"))
    implementation(project(":tenant"))

    // Spring starters
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-websocket")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-data-redis")

    // Spring Boot auto-configuration
    implementation("org.springframework.boot:spring-boot-autoconfigure")

    // Twilio SDK
    implementation("com.twilio.sdk:twilio:11.3.2")

    // MapStruct for DTO mapping
    implementation("org.mapstruct:mapstruct:1.6.3")
    annotationProcessor("org.mapstruct:mapstruct-processor:1.6.3")

    // Logging
    implementation("org.slf4j:slf4j-api")

    // Test dependencies
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
    testImplementation("com.h2database:h2")
    testImplementation("org.mockito:mockito-core")
    testImplementation(project(":knowledge")) // For scenario tests
}
