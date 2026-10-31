plugins { java; alias(libs.plugins.spring.boot) }
dependencies {
    implementation(platform(libs.spring.boot.bom))
    implementation(platform(libs.spring.cloud.gcp.bom))
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation(libs.spring.cloud.gcp.pubsub)
    developmentOnly(platform(libs.spring.boot.bom))
    developmentOnly(libs.spring.boot.docker.compose)
}
tasks.named<org.springframework.boot.gradle.tasks.run.BootRun>("bootRun") {
    workingDir = rootProject.projectDir
}
