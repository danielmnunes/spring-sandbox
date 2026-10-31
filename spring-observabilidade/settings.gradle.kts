pluginManagement { repositories { gradlePluginPortal() } }
dependencyResolutionManagement { repositories { mavenCentral() } }
rootProject.name = "spring-observabilidade"
include("gateway", "catalogo")
