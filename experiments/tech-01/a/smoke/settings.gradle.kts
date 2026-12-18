import org.gradle.api.initialization.resolve.RepositoriesMode

rootProject.name = "tech-01-a-smoke"
include("descriptor", "smoke-app")

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { mavenCentral() }
}
