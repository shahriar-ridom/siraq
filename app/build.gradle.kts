import java.util.Base64
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "app.wakt"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.wakt"
        minSdk = 26 // java.time + HijrahDate (lunar seasons) + variable fonts
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Backend config, first match wins: environment variable, then `.env` at the repo root,
        // then local.properties. Never commit `.env` or local.properties. Left empty, the app runs
        // fully offline and the Squads tab explains what's missing.
        //   SUPABASE_URL              / supabase.url
        //   SUPABASE_PUBLISHABLE_KEY  / supabase.publishableKey  (sb_publishable_…; never the secret key)
        //   GOOGLE_WEB_CLIENT_ID      / google.webClientId  (the *Web* OAuth client, not the Android one)
        val local = Properties().apply { rootProject.file("local.properties").takeIf { it.exists() }?.reader()?.use(::load) }
        val dotEnv = rootProject.file(".env").takeIf { it.exists() }?.readLines().orEmpty()
            .map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") && "=" in it }
            .associate { it.substringBefore("=").removePrefix("export ").trim() to it.substringAfter("=").trim().trim('"', '\'') }
        fun config(env: String, prop: String): String =
            System.getenv(env)?.takeIf { it.isNotBlank() } ?: dotEnv[env]?.takeIf { it.isNotBlank() } ?: local.getProperty(prop, "")
        buildConfigField("String", "SUPABASE_URL", "\"${config("SUPABASE_URL", "supabase.url")}\"")
        // The legacy anon JWT is still accepted as a fallback until Supabase retires it.
        val publishableKey = config("SUPABASE_PUBLISHABLE_KEY", "supabase.publishableKey")
            .ifBlank { config("SUPABASE_ANON_KEY", "supabase.anonKey") }
        // Anything in BuildConfig ships inside the APK. A secret key there would give anyone who
        // unzips the app full access to the database, bypassing RLS, so refuse to build.
        val looksSecret = publishableKey.startsWith("sb_secret_") || runCatching {
            String(Base64.getUrlDecoder().decode(publishableKey.split(".")[1])).contains("\"service_role\"")
        }.getOrDefault(false)
        check(!looksSecret) { "SUPABASE_PUBLISHABLE_KEY is a secret/service_role key. Use the sb_publishable_ key; the secret key never goes in the app." }
        buildConfigField("String", "SUPABASE_PUBLISHABLE_KEY", "\"$publishableKey\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${config("GOOGLE_WEB_CLIENT_ID", "google.webClientId")}\"")
    }

    buildTypes {
        // `-Psandbox` installs a debug copy beside the real app (own data, own server account),
        // for testing sign-in and restore without touching your history.
        debug {
            if (providers.gradleProperty("sandbox").isPresent) {
                applicationIdSuffix = ".sandbox"
                versionNameSuffix = "-sandbox"
            }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        // Release speed on a test phone: R8, AOT-compiled baseline profile, not debuggable.
        // Debug builds of Compose apps run several times slower (no ART optimisation, no
        // profile), so judge smoothness on this one. Signed with the debug key, so it installs
        // over a debug build and keeps the app's data: `./gradlew :app:installPreview`.
        create("preview") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }
    // The preview build talks to the same local Supabase as debug (cleartext to 127.0.0.1 only).
    sourceSets.getByName("preview") {
        res.srcDir("src/debug/res")
        manifest.srcFile("src/debug/AndroidManifest.xml")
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

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        optIn.add("androidx.compose.material3.ExperimentalMaterial3ExpressiveApi")
        optIn.add("kotlin.time.ExperimentalTime")
        optIn.add("androidx.compose.material3.ExperimentalMaterial3Api")
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.generateKotlin", "true")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    // Installs the baseline profile on sideloaded builds too (Play does it on its own).
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.material.views) // MaterialColors.harmonize + XML Theme.Material3 parent
    implementation(libs.navigation.compose)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.work.runtime.ktx)
    implementation(libs.glance.appwidget)
    implementation(libs.glance.material3)

    implementation(libs.adhan)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(platform(libs.supabase.bom))
    implementation(libs.supabase.postgrest)
    implementation(libs.supabase.auth)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.credentials)
    implementation(libs.credentials.play.services)
    implementation(libs.googleid)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}
