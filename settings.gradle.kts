pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "AndroidArcade"
include(":guessnumber")
include(":tictactoe")
include(":memorymatch")
include(":snake")
include(":whackamole")
include(":tapaline")