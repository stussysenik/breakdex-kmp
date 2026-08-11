import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.targets.js.testing.KotlinJsTest

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.sqldelight)
    alias(libs.plugins.skie)
}

kotlin {
    androidTarget {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }

    // Three Apple architectures, each emitting a `Breakdex` framework. The Kotlin
    // Gradle Plugin auto-creates `assembleXCFramework` from the shared baseName,
    // merging them into one .xcframework for the SwiftUI shell (D2). SKIE (applied
    // above) maps sealed classes → Swift enums and StateFlow → AsyncSequence into
    // the produced framework. baseName matches the module Swift imports.
    listOf(iosX64(), iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "Breakdex"
            // A bundle ID is required — the compiler cannot infer one from the
            // framework's exported Swift/Kotlin packages. Without it the produced
            // framework has no identifier and Swift cannot import it.
            freeCompilerArgs += "-Xbinary=bundleId=com.breakdex.shared"
        }
    }

    @OptIn(ExperimentalWasmDsl::class)
    wasmJs { browser() }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.datetime)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.json)
            implementation(libs.sqldelight.runtime)
            implementation(libs.sqldelight.coroutines)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
            implementation(libs.sqldelight.driver.android)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
            implementation(libs.sqldelight.driver.native)
        }
        wasmJsMain.dependencies {
            implementation(libs.ktor.client.js)
            // NOT libs.sqldelight.driver.web — that base artifact ships no wasm
            // classes. The dedicated web-worker-driver-wasm-js artifact holds the
            // real driver; kotlinx-browser-wasm-js supplies org.w3c.dom.Worker,
            // which the wasmJs stdlib does not bundle (Kotlin/JS does).
            implementation(libs.sqldelight.driver.web.wasm)
            implementation(libs.kotlinx.browser.wasm.js)
        }
        // Per-platform test drivers. The dynamic `sourceSets.androidTest` accessor
        // does not resolve at script compile time (only the main + common source
        // sets get typed accessors), so these use the explicit `by getting` form,
        // which resolves each source set by name at configuration time. The
        // Android source set was renamed `androidTest` -> `androidUnitTest` in
        // Kotlin 1.9, so the old name no longer resolves.
        val androidUnitTest by getting {
            dependencies {
                // NOT libs.sqldelight.driver.android — that driver needs a real
                // Context/instrumentation, which the JVM unit-test target lacks and
                // which makes store-flow tests crash with "No instrumentation
                // registered". The pure-JVM JdbcSqliteDriver runs fully headless.
                implementation(libs.sqldelight.driver.jdbc)
            }
        }
        val wasmJsTest by getting {
            dependencies {
                // Dedicated wasm driver artifact (base web-worker-driver has
                // no wasm classes) + browser for org.w3c.dom.Worker.
                implementation(libs.sqldelight.driver.web.wasm)
                implementation(libs.kotlinx.browser.wasm.js)
            }
        }
    }
}

// Schema-empty on purpose: the plugin is wired here so `store` (M2) only has to
// add .sq files, never touch the build. No .sq files exist yet.
sqldelight {
    databases {
        create("BreakdexDatabase") {
            packageName.set("com.breakdex.shared.db")
            generateAsync.set(true) // required by the web-worker driver (Wasm)
        }
    }
}

android {
    namespace = "com.breakdex.shared"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    defaultConfig { minSdk = libs.versions.android.minSdk.get().toInt() }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

// Store-flow tests (BreakdexStoreFlowTest, in commonTest) resolve their DB driver
// per-target: NativeSqliteDriver on iOS (headless, runs), JdbcSqliteDriver on
// android JVM (headless, runs), and createDefaultWebWorkerDriver on wasm. The wasm
// web-worker driver cannot load its worker script in the karma/ChromeHeadless
// harness — running it needs a real browser with OPFS (wasmJsBrowserTest). That
// execution is explicitly NOT PROVEN by verify_store.sh ("wasm store tests run
// headlessly — needs browser + OPFS"), and the store gate runs store tests ONLY on
// iosSimulatorArm64Test. So we exclude the store-flow tests from this target; they
// still compile here (type-checking the seam) but are not executed headlessly.
//
// Exclude via the Gradle TestFilter (KotlinJsTest extends AbstractTestTask, whose
// getFilter() exposes the canonical TestFilter.excludePatterns). The filter{} and
// excludeTestsMatching APIs live on org.gradle.api.tasks.testing.Test, which
// KotlinJsTest does NOT extend, so they are unavailable here.
tasks.named<KotlinJsTest>("wasmJsBrowserTest") {
    filter.excludeTestsMatching("*BreakdexStoreFlowTest*")
}

