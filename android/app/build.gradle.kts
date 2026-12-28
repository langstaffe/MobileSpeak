import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.result.ResolvedDependencyResult
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val mobileVersion = Properties().apply {
    rootProject.file("../AppVersion.xcconfig").inputStream().use { load(it) }
}.getProperty("MOBILE_SPEAK_VERSION").trim()
check(Regex("[0-9]+\\.[0-9]+\\.[0-9]+").matches(mobileVersion))

android {
    namespace = "dev.mobilespeak.mobilespeak"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }
    ndkVersion = "28.2.13676358"

    defaultConfig {
        applicationId = "dev.mobilespeak.mobilespeak"
        minSdk = 24
        targetSdk = 36
        versionCode = 13
        versionName = mobileVersion
        ndk { abiFilters += "arm64-v8a" }
        externalNativeBuild { cmake { arguments += "-DANDROID_STL=c++_shared" } }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        getByName("debug") {
            ndk { abiFilters += "x86_64" }
        }
    }

    sourceSets.getByName("androidTest").assets.directories.add("../../native/tests/contracts")

    buildFeatures { compose = true; prefab = true }
    externalNativeBuild { cmake { path = file("src/main/cpp/CMakeLists.txt"); version = "3.22.1" } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    packaging {
        jniLibs {
            useLegacyPackaging = true
            pickFirsts += "**/libc++_shared.so" // Same pinned NDK runtime also staged by the Rust build.
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

dependencies {
    implementation("com.google.oboe:oboe:1.9.3")
    val composeBom = platform("androidx.compose:compose-bom:2026.12.00")
    implementation(composeBom)
    implementation("androidx.appcompat:appcompat:1.8.0")
    androidTestImplementation(composeBom)
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.runtime:runtime-retain")
    implementation("androidx.window:window:1.5.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
}

listOf("arm64-v8a", "x86_64").forEach { abi ->
    val rustCore = tasks.register<Exec>("rustCore_${abi.replace('-', '_')}") {
        workingDir(rootProject.projectDir.parentFile)
        commandLine("bash", "tool/build_android_core.sh", abi)
        inputs.files(fileTree("../../native/src"), fileTree("../../native/assets/sounds"), file("../../native/Cargo.toml"), file("../../native/build.rs"), fileTree("../../native/models"), file("../../tool/prepare_audio_runtime.py"), file("../../tool/build_sherpa_fft.py"), file("../../tool/sherpa-onnx-fft.patch"), file("../../native/Cargo.lock"),
            file("../../native/.cargo/config.toml"), file("../../tool/build_android_core.sh"), file("../../tool/android.cmake"))
        inputs.files(fileTree("../../native/patched") { include("**/*.rs", "**/Cargo.toml") })
        outputs.dir("src/main/jniLibs/$abi")
    }
    val prepareTask = if (abi == "arm64-v8a") "preBuild" else "preDebugBuild"
    tasks.matching { it.name == prepareTask }.configureEach { dependsOn(rustCore) }
    // JNI merging reads the shared folder before ABI filtering.
    tasks.matching { it.name.endsWith("JniLibFolders") }.configureEach { mustRunAfter(rustCore) }
    tasks.matching { it.name.startsWith("buildCMake") && it.name.contains("[$abi]") }.configureEach { dependsOn(rustCore) }
}

val legalAssets = tasks.register<Sync>("prepareLegalAssets") {
    from("../../assets/legal") { include("**/*.md"); into("legal") }
    into(layout.buildDirectory.dir("generated/legalAssets"))
}
android.sourceSets.getByName("main").assets.directories.add("build/generated/legalAssets")
tasks.named("preBuild") { dependsOn(legalAssets) }

// The debug APK also ships the emulator ABI, which has additional dependencies.
listOf("debug", "release").forEach { variant ->
    val suffix = variant.replaceFirstChar { it.uppercaseChar() }
    val directory = "generated/licenseAssets/$variant"
    val licenseAssets = tasks.register<Exec>("package${suffix}Licenses") {
        val runtime = configurations.getByName("${variant}RuntimeClasspath").incoming
        val libraries = runtime.artifacts.resolvedArtifacts.zip(runtime.resolutionResult.rootComponent) { artifacts, root ->
            val direct = root.dependencies.filterIsInstance<ResolvedDependencyResult>()
                .filterNot { it.isConstraint }.map { it.selected.id }.toSet()
            artifacts.mapNotNull { artifact ->
                val id = artifact.id.componentIdentifier as? ModuleComponentIdentifier
                    ?: return@mapNotNull null
                // Multiplatform dependencies may resolve through an Android-specific module.
                val firstLevel = id in direct || direct.filterIsInstance<ModuleComponentIdentifier>()
                    .any { it.group == id.group && it.module + "-android" == id.module }
                val depth = if (firstLevel) "direct" else "indirect"
                "$depth:${id.group}:${id.module}:${id.version}"
            }.distinct().sorted().joinToString("\n")
        }
        dependsOn("rustCore_arm64_v8a")
        val targets = mutableListOf("aarch64-linux-android")
        if (variant == "debug") {
            dependsOn("rustCore_x86_64")
            targets.add("x86_64-linux-android")
        }
        val output = layout.buildDirectory.file("$directory/licenses.json")
        inputs.files("../../tool/package_licenses.py", "../../tool/android-apache-2.0.txt", "../../LICENSE", "../../THIRD_PARTY_NOTICES.md",
            "../../licenses", "../../native/Cargo.lock", "../../native/Cargo.toml",
            fileTree("../../native/patched") { include("**/Cargo.toml", "**/LICENSE*", "**/NOTICE*") })
        val revision = requireNotNull(android.ndkVersion)
        inputs.property("ndkVersion", revision)
        environment("MOBILESPEAK_NDK_VERSION", revision)
        inputs.property("targets", targets)
        inputs.property("libraries", libraries)
        doFirst { environment("MOBILESPEAK_ANDROID_LIBRARIES", libraries.get()) }
        outputs.file(output)
        commandLine(listOf("python3", "../../tool/package_licenses.py") + targets + output.get().asFile)
    }
    android.sourceSets.getByName(variant).assets.directories.add("build/$directory")
    tasks.matching { it.name == "pre${suffix}Build" }.configureEach { dependsOn(licenseAssets) }
}
