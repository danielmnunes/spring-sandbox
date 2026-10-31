dependencyResolutionManagement {
    repositories { mavenCentral() }
}

rootProject.name = "spring-gcp-pubsub"
include("publisher", "subscriber")
