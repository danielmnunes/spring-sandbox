plugins {
    java
    id("org.springframework.boot") version "4.1.2"
}

group = "br.com.sandbox"
version = "0.0.1-SNAPSHOT"
java { toolchain { languageVersion = JavaLanguageVersion.of(25) } }
repositories { mavenCentral() }

dependencies {
    implementation(platform("org.springframework.boot:spring-boot-dependencies:4.1.2"))
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("io.kurrent:kurrentdb-client:1.2.1")
    implementation("com.fasterxml.jackson.core:jackson-databind")
    developmentOnly(platform("org.springframework.boot:spring-boot-dependencies:4.1.2"))
    developmentOnly("org.springframework.boot:spring-boot-docker-compose")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
tasks.withType<Test> { useJUnitPlatform() }
