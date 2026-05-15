plugins {
    `java-library`
    `maven-publish`
    id("org.springframework.boot") version "3.2.3" apply false
    id("io.spring.dependency-management") version "1.1.4"
    jacoco
}

group = "com.nadeex.spring"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

val githubUser: String  = (findProperty("gpr.user")  as String?) ?: System.getenv("GITHUB_ACTOR") ?: ""
val githubToken: String = (findProperty("gpr.key")   as String?) ?: System.getenv("GITHUB_TOKEN") ?: ""

repositories {
    mavenLocal()
    mavenCentral()
}

dependencyManagement {
    imports {
        mavenBom(org.springframework.boot.gradle.plugin.SpringBootPlugin.BOM_COORDINATES)
    }
}

dependencies {

    // ── Transitive API deps — consumers get these automatically ──────────────
    // Services using this library get actuator + prometheus without declaring them
    api("org.springframework.boot:spring-boot-starter-actuator")
    api("io.micrometer:micrometer-registry-prometheus")

    // ── Compile-only — consuming app brings its own implementation ───────────
    // Micrometer Tracing API (bridge = otel or brave — chosen by the service)
    compileOnly("io.micrometer:micrometer-tracing")

    // Servlet API (provided by the consuming web app)
    compileOnly("org.springframework.boot:spring-boot-starter-web")

    compileOnly("org.projectlombok:lombok")
    annotationProcessor("org.projectlombok:lombok")

    // ── Test ─────────────────────────────────────────────────────────────────
    testImplementation("org.springframework.boot:spring-boot-starter-web")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-starter-actuator")
    // Brave bridge provides a real Tracer for integration tests
    testImplementation("io.micrometer:micrometer-tracing-bridge-brave")
    testImplementation("io.micrometer:micrometer-tracing-test")
    testImplementation("org.junit.jupiter:junit-jupiter")
    testCompileOnly("org.projectlombok:lombok")
    testAnnotationProcessor("org.projectlombok:lombok")
}

tasks.withType<Test> {
    useJUnitPlatform()
}

tasks.test {
    finalizedBy(tasks.jacocoTestReport)
}

tasks.jacocoTestReport {
    dependsOn(tasks.test)
    reports {
        xml.required.set(true)
        html.required.set(true)
    }
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            groupId    = "com.nadeex.spring"
            artifactId = "observability"
            from(components["java"])

            versionMapping {
                usage("java-api")     { fromResolutionOf("runtimeClasspath") }
                usage("java-runtime") { fromResolutionResult() }
            }

            pom {
                name.set("Nadeex Spring Observability")
                description.set("Spring Boot auto-configuration for observability: Actuator, Prometheus metrics, Micrometer Tracing MDC bridge, and /actuator/info enrichment")
                url.set("https://github.com/Nadee95/nadeex-spring-observability")
                licenses {
                    license {
                        name.set("MIT License")
                        url.set("https://opensource.org/licenses/MIT")
                    }
                }
                developers {
                    developer {
                        id.set("nadee95")
                        name.set("Nadeeka Dilhan")
                    }
                }
                scm {
                    connection.set("scm:git:git://github.com/Nadee95/nadeex-spring-observability.git")
                    developerConnection.set("scm:git:ssh://github.com/Nadee95/nadeex-spring-observability.git")
                    url.set("https://github.com/Nadee95/nadeex-spring-observability")
                }
            }
        }
    }
    repositories {
        mavenLocal()
        maven {
            name = "GitHubPackages"
            url  = uri("https://maven.pkg.github.com/Nadee95/nadeex-spring-observability")
            credentials {
                username = githubUser
                password = githubToken
            }
        }
    }
}

