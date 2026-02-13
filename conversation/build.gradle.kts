dependencies {
    // Module dependencies
    implementation(project(":domain-core"))
    implementation(project(":tenant"))
    implementation(project(":booking"))
    implementation(project(":knowledge"))
    implementation(project(":integration"))

    // Spring starters
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-data-redis")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-validation")

    // Spring AI for Anthropic Claude
    implementation("org.springframework.ai:spring-ai-anthropic")

    // Token counting for Claude
    implementation("com.knuddels:jtokkit:1.0.0")

    // JSON processing
    implementation("com.fasterxml.jackson.core:jackson-databind")
    implementation("com.fasterxml.jackson.datatype:jackson-datatype-jsr310")
    implementation("com.fasterxml.jackson.datatype:jackson-datatype-jdk8")

    // Test dependencies
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
    testImplementation("com.h2database:h2")
}
