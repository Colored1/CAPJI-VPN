pluginManagement {
    repositories {
        gradlePluginPortal()
        google()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "CAPJI-VPN"

include(":app")

// The OpenVPN engine (ics-openvpn) is fetched by scripts/fetch-engine.sh (also run by CI).
// It is built as an Android library through engine/openvpn.gradle.kts.
val engineSources = file("third_party/ics-openvpn/main")
if (!engineSources.resolve("src/main/cpp/CMakeLists.txt").exists()) {
    throw GradleException(
        "OpenVPN engine sources are missing. Run ./scripts/fetch-engine.sh first " +
            "(it clones ics-openvpn with its submodules into third_party/ics-openvpn)."
    )
}
include(":openvpn")
project(":openvpn").projectDir = engineSources
project(":openvpn").buildFileName = "../../../engine/openvpn.gradle.kts"
