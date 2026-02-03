dependencies {
    // Module dependencies
    implementation(project(":domain-core"))
    implementation(project(":conversation"))

    // Spring starters
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-websocket")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-validation")

    // Spring Boot auto-configuration
    implementation("org.springframework.boot:spring-boot-autoconfigure")

    // Twilio SDK
    implementation("com.twilio.sdk:twilio:11.3.2")

    // Logging
    implementation("org.slf4j:slf4j-api")

    // Test dependencies
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.mockito:mockito-core")
}
