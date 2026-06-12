pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    // Modern projelerde tavsiye edilen satır (opsiyonel ama iyi olur)
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // ✅ Zemberek için gerekli repo
        maven { url = uri("https://raw.github.com/ahmetaa/maven-repo/master") }

        google()
        mavenCentral()
    }
}

rootProject.name = "SesliCeviriUygulamasi"
include(":app")
