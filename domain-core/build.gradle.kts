dependencies {
    // Only basic annotations - pure domain, no Spring dependencies
    compileOnly("jakarta.persistence:jakarta.persistence-api")
    compileOnly("jakarta.validation:jakarta.validation-api")
    implementation("org.slf4j:slf4j-api")
}
