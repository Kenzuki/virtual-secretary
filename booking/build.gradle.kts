dependencies {
    // Module dependencies
    implementation(project(":domain-core"))
    implementation(project(":tenant"))

    // Spring starters
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-validation")
}
