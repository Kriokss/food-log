plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.foodlog"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    ndkVersion = "30.0.16248370"

    defaultConfig {
        applicationId = "app.foodlog"
        minSdk = 33
        targetSdk = 37
        versionCode = 10 // stays above Food Log Lite, which this app can be installed over
        versionName = "1.0.1"
        // A second copy with its own empty log, for trying things out: -PtestCopy
        if (project.hasProperty("testCopy")) applicationIdSuffix = ".test"
        ndk { abiFilters += "arm64-v8a" }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // Personal build. Use your own key before publishing anywhere.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    buildFeatures { compose = true }
}

// Builds the Rust core and hands the .so to the app.
abstract class CargoBuild @Inject constructor(private val exec: ExecOperations) : DefaultTask() {
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE) abstract val sources: ConfigurableFileCollection
    @get:Internal abstract val crate: DirectoryProperty
    @get:Internal abstract val targetDir: DirectoryProperty
    @get:Input abstract val ndk: Property<String>
    @get:OutputDirectory abstract val out: DirectoryProperty

    @TaskAction fun build() {
        val windows = System.getProperty("os.name").startsWith("Windows")
        val host = when {
            windows -> "windows-x86_64"
            System.getProperty("os.name").startsWith("Mac") -> "darwin-x86_64"
            else -> "linux-x86_64"
        }
        val bin = "${ndk.get()}/toolchains/llvm/prebuilt/$host/bin"
        val clang = "$bin/aarch64-linux-android33-clang" + if (windows) ".cmd" else ""
        val cargo = File(System.getProperty("user.home"), ".cargo/bin/cargo" + if (windows) ".exe" else "")
        exec.exec {
            workingDir(crate)
            environment("CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER", clang)
            environment("CC_aarch64_linux_android", clang)
            environment("AR_aarch64_linux_android", "$bin/llvm-ar" + if (windows) ".exe" else "")
            environment("CARGO_TARGET_DIR", targetDir.get().asFile.path)
            // Keeps the builder's home folder (and user name) out of the finished library.
            environment("CARGO_ENCODED_RUSTFLAGS", "--remap-path-prefix=${System.getProperty("user.home")}=/build")
            environment("PATH", cargo.parent + File.pathSeparator + System.getenv("PATH"))
            commandLine(cargo.path, "build", "--release", "--lib", "--target", "aarch64-linux-android")
        }
        targetDir.file("aarch64-linux-android/release/libfoodcore.so").get().asFile
            .copyTo(out.file("arm64-v8a/libfoodcore.so").get().asFile, overwrite = true)
    }
}

val cargoBuild = tasks.register<CargoBuild>("cargoBuild") {
    val core = rootProject.layout.projectDirectory.dir("core")
    crate = core
    sources.from(core.dir("src"), core.file("Cargo.toml"), core.file("Cargo.lock"))
    targetDir = layout.buildDirectory.dir("cargo")
    ndk = androidComponents.sdkComponents.ndkDirectory.map { it.asFile.path }
}
androidComponents.onVariants { it.sources.jniLibs?.addGeneratedSourceDirectory(cargoBuild, CargoBuild::out) }

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.health.connect:connect-client:1.1.0")
    implementation("com.google.android.gms:play-services-fitness:21.2.0")
}
