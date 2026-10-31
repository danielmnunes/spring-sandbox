plugins {
    id("org.springframework.boot") version "4.1.2" apply false
}

subprojects {
    apply(plugin = "java")
    group = "br.com.sandbox"
    version = "0.0.1-SNAPSHOT"
    repositories { mavenCentral() }
    configure<JavaPluginExtension> { toolchain { languageVersion = JavaLanguageVersion.of(25) } }
}
