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

rootProject.name = "TipsyMuse"

include(":app")
include(":embedded-picker-core")
project(":embedded-picker-core").projectDir = file("../Chimera/Kotlin/t8rin/embedded-picker-core")

includeBuild("../miuix") {
    dependencySubstitution {
        substitute(module("top.yukonga.miuix.kmp:miuix-core")).using(project(":miuix-core"))
        substitute(module("top.yukonga.miuix.kmp:miuix-ui")).using(project(":miuix-ui"))
        substitute(module("top.yukonga.miuix.kmp:miuix-preference")).using(project(":miuix-preference"))
        substitute(module("top.yukonga.miuix.kmp:miuix-icons-symbol")).using(project(":miuix-icons-symbol"))
    }
}
