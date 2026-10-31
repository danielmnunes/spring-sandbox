plugins { alias(libs.plugins.spring.boot) apply false }

subprojects {
    group = "br.com.sandbox"
    version = "0.0.1-SNAPSHOT"
    plugins.withId("java") {
        configure<JavaPluginExtension> { toolchain { languageVersion = JavaLanguageVersion.of(25) } }
    }
}
