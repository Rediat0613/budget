import com.android.build.api.artifact.SingleArtifact
import javax.xml.parsers.DocumentBuilderFactory

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.budget.et"
    compileSdk {
        version = release(36) { minorApiLevel = 1 }
    }

    buildToolsVersion = "36.1.0"

    defaultConfig {
        applicationId = "app.budget.et"
        minSdk = 33
        // Android 17 (37) delays SMS containing one-time codes for apps that target it.
        targetSdk = 36
        versionCode = 16
        versionName = "0.15"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(project(":parser"))
    implementation(platform("androidx.compose:compose-bom:2026.03.00"))
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation("androidx.compose.material3:material3")
    implementation("net.zetetic:sqlcipher-android:4.22.0")
    // SQLCipher is built on this but does not pass it on to the compiler.
    implementation("androidx.sqlite:sqlite:2.7.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation(kotlin("test-junit"))
}

/** Fails the build if the app, or any library in it, asks for a permission that is not listed here. */
abstract class CheckPermissions : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val manifest: RegularFileProperty

    @get:Input
    abstract val allowed: SetProperty<String>

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun check() {
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(manifest.get().asFile)
        val found = listOf("uses-permission", "uses-permission-sdk-23").flatMap { tag ->
            val nodes = document.getElementsByTagName(tag)
            (0 until nodes.length).map { nodes.item(it).attributes.getNamedItem("android:name").nodeValue }
        }.toSet()
        val unexpected = found - allowed.get()
        if (unexpected.isNotEmpty()) {
            throw GradleException("Unapproved permissions in the app: ${unexpected.joinToString()}")
        }
        report.get().asFile.writeText(found.sorted().joinToString("\n", postfix = "\n"))
    }
}

androidComponents {
    onVariants { variant ->
        val name = variant.name.replaceFirstChar(Char::uppercase)
        val check = tasks.register<CheckPermissions>("check${name}Permissions") {
            manifest = variant.artifacts.get(SingleArtifact.MERGED_MANIFEST)
            allowed = variant.applicationId.map { id ->
                setOf(
                    "android.permission.RECEIVE_SMS",
                    "android.permission.READ_SMS",
                    "android.permission.USE_BIOMETRIC",
                    // Private to this app; added by AndroidX to protect its internal broadcasts.
                    "$id.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
                )
            }
            report = layout.buildDirectory.file("reports/permissions/${variant.name}.txt")
        }
        tasks.matching { it.name == "package$name" }.configureEach { dependsOn(check) }
    }
}
