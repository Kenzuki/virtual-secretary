dependencies {
    // Module dependencies
    implementation(project(":domain-core"))

    // Spring starters (no Boot plugin - this is a library!)
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-validation")
}
