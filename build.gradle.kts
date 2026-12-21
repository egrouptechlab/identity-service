/**
 * ------------------------------------------------------------
 * Build Configuration for Spring Boot Application
 * ------------------------------------------------------------
 * This Gradle build script is configured for a Spring Boot application using Java 25.
 * It includes dependencies for JPA, Redis, Web, Security, and testing.
 */
plugins {
    java
    id("org.springframework.boot") version "3.5.16"
    id("io.spring.dependency-management") version "1.1.7"
    id("com.diffplug.spotless") version "8.12.0"
}

val mockitoAgent: Configuration = configurations.create("mockitoAgent")

// Project Metadata
group = "com.stride"
version = "0.0.1-SNAPSHOT"

var jacksonVersion = "2.21.1"

/*
 * ------------------------------------------------------------
 * Java Configuration
 * ------------------------------------------------------------
 * We use Gradle Toolchains to enforce Java 25, regardless of the developer's locally installed version.
 */
java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

/*
 * ------------------------------------------------------------
 * Repositories
 * ------------------------------------------------------------
 * Defines where dependencies are downloaded from.
 */
repositories {
    mavenCentral()
}

/*
 * Lombok 1.18.40+ is the first line that supports JDK 25; Boot 3.5's managed version is older.
 */
extra["lombok.version"] = "1.18.46"

/*
 * ------------------------------------------------------------
 * Dependencies
 * ------------------------------------------------------------
 * We include dependencies for persistence, web, security, JSON handling, and testing.
 */

dependencyManagement {
    imports {
        mavenBom("org.springframework.cloud:spring-cloud-dependencies:2025.0.0")
    }
}
dependencies {
    // Persistence & Cache
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-data-redis")
    implementation("org.springframework.boot:spring-boot-starter-amqp")
    runtimeOnly("com.microsoft.sqlserver:mssql-jdbc")


    // Web & Configuration
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.cloud:spring-cloud-starter-config")
    implementation("io.micrometer:micrometer-registry-prometheus")

    // Security: opaque session tokens in Redis; Nimbus (via oauth2-jose) signs the RS256 grants JWT for peers
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.security:spring-security-oauth2-jose")

    // JSON Handling
    implementation("com.fasterxml.jackson.core:jackson-databind")
    implementation("com.fasterxml.jackson.datatype:jackson-datatype-jsr310:$jacksonVersion")

    // Tooling & Productivity
    compileOnly("org.projectlombok:lombok")
    annotationProcessor("org.projectlombok:lombok")
    testCompileOnly("org.projectlombok:lombok")
    testAnnotationProcessor("org.projectlombok:lombok")
    developmentOnly("org.springframework.boot:spring-boot-devtools")

    // Testing
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.security:spring-security-test")
    // Architecture rules (ArchitectureTest): module dependencies stay one-way
    testImplementation("com.tngtech.archunit:archunit-junit5:1.4.1")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    mockitoAgent("org.mockito:mockito-core") {
        isTransitive = false
    }
}

/**
 * ------------------------------------------------------------
 * Task Customization
 * ------------------------------------------------------------
 * Exclude Lombok from the final JAR to avoid unnecessary dependencies in production.
 * ScopedValue (used by the audit context) is final in Java 25, so no preview flags are needed.
 */
tasks.withType<Test> {
    useJUnitPlatform()
    // Start Mockito as a JVM agent so tests do not rely on runtime self-attach.
    jvmArgs("-javaagent:${mockitoAgent.singleFile.absolutePath}")
}

// Java formatting: spotlessApply rewrites the files, spotlessCheck only reports. Line length and indent
// are set in config/eclipse-formatter.properties.
spotless {
    java {
        target("src/*/java/**/*.java")
        eclipse().configFile("config/eclipse-formatter.properties")
        removeUnusedImports()
        trimTrailingWhitespace()
        endWithNewline()
    }
}

// bootRun and bootJar both read the main class from here.
springBoot {
    mainClass.set("com.stride.identity.StrideIdentityApplication")
}

tasks.bootJar {
    exclude("org/projectlombok/**")
}


// Only the runnable boot jar: docker/Dockerfile copies build/libs/*.jar as the single app.jar.
tasks.jar {
    enabled = false
}
