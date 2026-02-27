dependencies {
    // Module dependencies
    implementation(project(":domain-core"))

    // Spring starters (no Boot plugin - this is a library!)
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-validation")

    // Jackson for JSON serialization in JPA converters
    implementation("com.fasterxml.jackson.core:jackson-databind")

    // MapStruct for DTO mapping
    implementation("org.mapstruct:mapstruct:1.6.3")
    annotationProcessor("org.mapstruct:mapstruct-processor:1.6.3")

    // Test dependencies
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
    testImplementation("com.h2database:h2")
}
