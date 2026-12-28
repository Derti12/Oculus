rootProject.name = "Oculus"

// A plugin of its own with its own git repository and build, cloned into this folder or not; see README.md.
if (file("StormCorePlugin/settings.gradle.kts").exists()) {
    includeBuild("StormCorePlugin")
    // Lets StormCorePlugin compile against the API of this build.
    includeBuild(".")
}
