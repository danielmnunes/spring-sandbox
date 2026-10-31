plugins { java; id("org.springframework.boot") }
dependencies {
    implementation(platform("org.springframework.boot:spring-boot-dependencies:4.1.2"))
    implementation(platform("com.google.cloud:spring-cloud-gcp-dependencies:8.3.1"))
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("com.google.cloud:spring-cloud-gcp-starter-pubsub")
    developmentOnly(platform("org.springframework.boot:spring-boot-dependencies:4.1.2"))
    developmentOnly("org.springframework.boot:spring-boot-docker-compose")
}

tasks.named<org.springframework.boot.gradle.tasks.run.BootRun>("bootRun") {
    workingDir = rootProject.projectDir
}
