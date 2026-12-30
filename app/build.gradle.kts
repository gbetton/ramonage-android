import com.android.build.api.variant.ResValue
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.io.ByteArrayOutputStream
import java.net.URI
import java.util.Properties
import javax.inject.Inject

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.openapi.generator)
    alias(libs.plugins.kover)
    alias(libs.plugins.roborazzi)
}

// local.properties is ignored by Git: it holds the settings of this machine, such as the back end URL.
val localProperties =
    Properties().apply {
        val file = rootProject.file("local.properties")
        if (file.isFile) file.inputStream().use(::load)
    }

/** A setting from -P, ~/.gradle/gradle.properties or local.properties, in this order. */
fun setting(name: String): String? = providers.gradleProperty(name).orNull ?: localProperties.getProperty(name)

/** The back end URL of a build type, checked and ending with a slash, as Retrofit requires. */
fun backendUrl(buildType: String): String? =
    setting("ramonage.backendUrl.$buildType")?.trim()?.let { url ->
        val uri = URI(url)
        require(uri.scheme in setOf("http", "https") && !uri.host.isNullOrEmpty()) {
            "ramonage.backendUrl.$buildType must be an http or https URL, not \"$url\""
        }
        url.removeSuffix("/") + "/"
    }

// The local back end, reached through `adb reverse` (see reverseBackendPort below and README.md), on the emulator
// and on a USB device alike: Android 17 forbids local network addresses, such as the emulator's 10.0.2.2, to apps
// without the ACCESS_LOCAL_NETWORK runtime permission, but not the device's own localhost.
val debugBackendUrl = backendUrl("debug") ?: "http://localhost:8080/"

// The OAuth client ID of the local back end, given to Google as serverClientId: Google addresses the ID token to it,
// and the back end accepts only such tokens. Set per machine, like the back end's GOOGLE_CLIENT_ID; without it the
// app builds, and its sign-in says that it is not configured.
val localGoogleClientId = setting("ramonage.googleClientId.local")?.trim().orEmpty()

// The test instance of ramonage-web, whose front end forwards /api to its back end (docs/DEPLOYMENT.md there).
val stagingBackendUrl = backendUrl("staging") ?: "https://ramonage-betton-test.web.app/"

// The test instance has its own OAuth client: its ID is set apart, as the local back end's may differ.
val stagingGoogleClientId = setting("ramonage.googleClientId.staging")?.trim().orEmpty()

// The key of the test app, its own: Android only updates an app with an APK signed by the same key, and CI builds the
// APK published on GitHub (README.md, "Test releases"). Without it, the test app is signed with the debug key of this
// machine, as "Ramonage local", and cannot be updated from GitHub.
val stagingKeystore = setting("ramonage.staging.keystore")?.trim()?.takeIf { it.isNotEmpty() }

// The version of the test app grows with each commit of main: "0.1.0.57" is the 57th. The version of the production
// releases is left alone.
val commitCount =
    providers
        .exec { commandLine("git", "rev-list", "--count", "HEAD") }
        .standardOutput.asText
        .map { it.trim().toInt() }

// No default: a release build must name its back end, so that it can never reach a local one by mistake.
val releaseBackendUrl = backendUrl("release")

// The OAuth client of the release build's instance, with no default either: never the local back end's.
val releaseGoogleClientId = setting("ramonage.googleClientId.release")?.trim().orEmpty()

// The app that Firebase knows for each build type, in the project of its instance, by the names of the resources that
// Firebase reads at start (README.md, "Firebase"). Without all of them the app builds, and is never notified.
val firebaseResources =
    mapOf("debug" to "local", "staging" to "staging", "release" to "release").mapValues { (_, instance) ->
        fun firebase(name: String) = setting("ramonage.firebase.$name.$instance")?.trim().orEmpty()
        val appId = firebase("appId")
        val resources =
            mapOf(
                "project_id" to firebase("projectId"),
                "google_app_id" to appId,
                "google_api_key" to firebase("apiKey"),
                // The number of the project, in the middle of "1:<number>:android:<app>".
                "gcm_defaultSenderId" to appId.split(":").getOrElse(1) { "" },
            )
        if (resources.values.any { it.isEmpty() }) emptyMap() else resources
    }

android {
    namespace = "com.gbetton.ramonage"
    // Android 17 with its minor release 2 (API 37.2), required by the latest AndroidX libraries.
    compileSdk {
        version =
            release(37) {
                minorApiLevel = 2
            }
    }

    defaultConfig {
        applicationId = "com.gbetton.ramonage"
        minSdk = 29
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
    }

    signingConfigs {
        stagingKeystore?.let { path ->
            create("staging") {
                storeFile = rootProject.file(path)
                storePassword = setting("ramonage.staging.keystorePassword")
                keyAlias = "ramonage-test"
                // A PKCS12 keystore has one password, for itself and its keys.
                keyPassword = storePassword
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            buildConfigField("String", "BACKEND_URL", "\"$debugBackendUrl\"")
            buildConfigField("String", "GOOGLE_CLIENT_ID", "\"$localGoogleClientId\"")
            // The GitHub release that holds the updates of the app (feature/update): none for the local app.
            buildConfigField("String", "UPDATE_RELEASE", "\"\"")
        }
        // The test instance, installed next to the local one ("Ramonage local") as "Ramonage test".
        create("staging") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".staging"
            signingConfigs.findByName("staging")?.let { signingConfig = it }
            buildConfigField("String", "BACKEND_URL", "\"$stagingBackendUrl\"")
            buildConfigField("String", "GOOGLE_CLIENT_ID", "\"$stagingGoogleClientId\"")
            // Signed with another key, the app could not be updated.
            val updateRelease = if (stagingKeystore == null) "" else "tags/test"
            buildConfigField("String", "UPDATE_RELEASE", "\"$updateRelease\"")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            buildConfigField("String", "BACKEND_URL", "\"${releaseBackendUrl.orEmpty()}\"")
            buildConfigField("String", "GOOGLE_CLIENT_ID", "\"$releaseGoogleClientId\"")
            buildConfigField("String", "UPDATE_RELEASE", "\"latest\"")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
        resValues = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    sourceSets {
        named("main") {
            kotlin.directories.add(
                layout.buildDirectory
                    .dir("generated/openapi/src/main/kotlin")
                    .get()
                    .asFile.path,
            )
        }
    }

    testOptions {
        unitTests {
            // Robolectric runs the Compose UI tests on the JVM and needs the Android resources.
            isIncludeAndroidResources = true
        }
    }

    lint {
        warningsAsErrors = true
        abortOnError = true
        // Newer versions are proposed by Dependabot, in their own pull requests: lint must not fail the build
        // on the day a new version is published.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
    }
}

androidComponents {
    onVariants { variant ->
        firebaseResources[variant.buildType].orEmpty().forEach { (name, value) ->
            variant.resValues.put(variant.makeResValueKey("string", name), ResValue(value))
        }
    }
    onVariants(selector().withBuildType("staging")) { variant ->
        variant.outputs.forEach { output ->
            val release = output.versionName.get()
            output.versionCode.set(commitCount)
            output.versionName.set(commitCount.map { "$release.$it" })
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        allWarningsAsErrors.set(true)
    }
}

// Robolectric needs Java 21 to run the Android 17 (API 37) sandbox of the UI tests; Gradle downloads it if needed.
tasks.withType<Test>().configureEach {
    javaLauncher.set(javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(21)) })
}

tasks.register("checkReleaseBackendUrl") {
    val url = releaseBackendUrl
    doLast {
        check(!url.isNullOrEmpty()) {
            "Set ramonage.backendUrl.release (in local.properties or with -P) to build a release."
        }
    }
}
tasks.matching { it.name == "preReleaseBuild" }.configureEach { dependsOn("checkReleaseBackendUrl") }

/**
 * Forwards a port of each connected device to the same port of this computer, with `adb reverse`; only of the device
 * named by ANDROID_SERIAL when it is set, as `installDebug` installs only there.
 */
abstract class ReverseBackendPort
    @Inject
    constructor(
        private val exec: ExecOperations,
    ) : DefaultTask() {
        @get:Input
        abstract val adb: Property<String>

        @get:Input
        abstract val port: Property<Int>

        @get:Input
        @get:Optional
        abstract val serial: Property<String>

        @TaskAction
        fun reverse() {
            val devices = ByteArrayOutputStream()
            exec.exec {
                commandLine(adb.get(), "devices")
                standardOutput = devices
            }
            devices
                .toString()
                .lines()
                .drop(1)
                .filter { it.endsWith("\tdevice") }
                .map { it.substringBefore('\t') }
                .filter { !serial.isPresent || it == serial.get() }
                .forEach { serial ->
                    exec.exec {
                        commandLine(
                            adb.get(),
                            "-s",
                            serial,
                            "reverse",
                            "tcp:${port.get()}",
                            "tcp:${port.get()}",
                        )
                    }
                }
        }
    }

// After `./gradlew installDebug`, the devices reach the local back end at once. Android Studio installs the app
// without this task: run `adb reverse` by hand there (see README.md).
val debugBackendUri = URI(debugBackendUrl)
if (debugBackendUri.host in setOf("localhost", "127.0.0.1")) {
    val reverseBackendPort =
        tasks.register<ReverseBackendPort>("reverseBackendPort") {
            description = "Forwards the port of the local back end from the connected devices to this computer."
            adb.set(androidComponents.sdkComponents.adb.map { it.asFile.path })
            port.set(debugBackendUri.port.takeIf { it != -1 } ?: 80)
            serial.set(providers.environmentVariable("ANDROID_SERIAL"))
        }
    tasks.matching { it.name == "installDebug" }.configureEach { finalizedBy(reverseBackendPort) }
}

// The API contract, downloaded once per commit of ramonage-web (see ramonage.api.commit in gradle.properties).
val apiCommit = providers.gradleProperty("ramonage.api.commit")
val downloadApiContract =
    tasks.register("downloadApiContract") {
        val commit = apiCommit
        val output = layout.buildDirectory.file("openapi/openapi.yaml")
        inputs.property("commit", commit)
        outputs.file(output)
        outputs.cacheIf { true }
        doLast {
            val url = "https://raw.githubusercontent.com/gbetton/ramonage-web/${commit.get()}/api/openapi.yaml"
            output.get().asFile.apply {
                parentFile.mkdirs()
                writeBytes(URI(url).toURL().readBytes())
            }
        }
    }

openApiGenerate {
    generatorName.set("kotlin")
    library.set("jvm-retrofit2")
    inputSpec.set(layout.buildDirectory.file("openapi/openapi.yaml"))
    outputDir.set(layout.buildDirectory.dir("generated/openapi"))
    packageName.set("com.gbetton.ramonage.api")
    apiPackage.set("com.gbetton.ramonage.api")
    modelPackage.set("com.gbetton.ramonage.api.model")
    // Only the interfaces, the models and the helper they import: the HTTP client is built by the app
    // (core/network).
    globalProperties.set(mapOf("apis" to "", "models" to "", "supportingFiles" to "CollectionFormats.kt"))
    configOptions.set(
        mapOf(
            "serializationLibrary" to "kotlinx_serialization",
            "useCoroutines" to "true",
            "enumPropertyNaming" to "UPPERCASE",
            "dateLibrary" to "string",
        ),
    )
    // Identifiers as text, like the dates: kotlinx.serialization has no serializer for java.util.UUID.
    typeMappings.set(mapOf("UUID" to "kotlin.String"))
    importMappings.set(mapOf("UUID" to "kotlin.String"))
    generateApiTests.set(false)
    generateModelTests.set(false)
    generateApiDocumentation.set(false)
    generateModelDocumentation.set(false)
}
tasks.named("openApiGenerate") { dependsOn(downloadApiContract) }
tasks.matching { it.name.startsWith("compile") && it.name.endsWith("Kotlin") }.configureEach {
    dependsOn("openApiGenerate")
}

kover {
    reports {
        filters {
            excludes {
                // Generated code: the API client, BuildConfig and the singletons of the Compose compiler.
                packages(
                    "com.gbetton.ramonage.api",
                    "com.gbetton.ramonage.api.model",
                    "com.gbetton.ramonage.api.infrastructure",
                )
                classes("com.gbetton.ramonage.BuildConfig", "*ComposableSingletons*")
                annotatedBy("androidx.compose.ui.tooling.preview.Preview")
                // They call system services that do not exist on the JVM (Credential Manager, AuthorizationClient,
                // Android Keystore, package installer, Firebase Cloud Messaging):
                // they are tried on a device, and the tests replace them through their interfaces.
                classes(
                    "com.gbetton.ramonage.feature.signin.CredentialManagerGoogleAccounts",
                    "com.gbetton.ramonage.feature.signin.AuthorizationServerCodes*",
                    "com.gbetton.ramonage.core.session.KeystoreCookieCipher",
                    "com.gbetton.ramonage.feature.update.PackageAppInstaller*",
                    "com.gbetton.ramonage.feature.phone.FirebasePhoneMessaging",
                )
            }
        }
        variant("debug") {
            verify {
                rule {
                    minBound(80)
                }
            }
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.paging.compose)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.androidx.car.app)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)
    implementation(libs.play.services.auth)
    implementation(libs.firebase.messaging)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.okhttp)

    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.paging.testing)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.androidx.car.app.testing)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
}
