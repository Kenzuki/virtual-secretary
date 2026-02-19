dependencies {
    // Module dependencies
    implementation(project(":domain-core"))
    implementation(project(":conversation"))
    implementation(project(":tenant"))
    implementation(project(":booking"))  // For event infrastructure

    // Spring starters
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-websocket")
    implementation("org.springframework.boot:spring-boot-starter-restclient")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-data-redis")

    // Spring Boot auto-configuration
    implementation("org.springframework.boot:spring-boot-autoconfigure")

    // Twilio SDK
    implementation("com.twilio.sdk:twilio:11.3.2")

    // Apache HttpClient 5 for connection pooling (Etap 10.3)
    implementation("org.apache.httpcomponents.client5:httpclient5:5.2.1")

    // JJWT for WebSocket stream token authentication (Finding #5)
    implementation("io.jsonwebtoken:jjwt-api:0.12.6")
    runtimeOnly("io.jsonwebtoken:jjwt-impl:0.12.6")
    runtimeOnly("io.jsonwebtoken:jjwt-jackson:0.12.6")

    // MapStruct for DTO mapping
    implementation("org.mapstruct:mapstruct:1.6.3")
    annotationProcessor("org.mapstruct:mapstruct-processor:1.6.3")

    // Logging
    implementation("org.slf4j:slf4j-api")

    // Lombok for cleaner code
    compileOnly("org.projectlombok:lombok")
    annotationProcessor("org.projectlombok:lombok")

    // Micrometer for metrics export (Etap 10.3)
    implementation("io.micrometer:micrometer-core")

    // Test dependencies
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
    testImplementation("com.h2database:h2")
    testImplementation("org.mockito:mockito-core")
    testImplementation(project(":knowledge")) // For scenario tests
}
