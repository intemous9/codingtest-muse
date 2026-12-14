import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
}

// API トークンなどの秘密情報はリポジトリに含めず、
// gitignore 対象の local.properties（または環境変数）から読み込む。
// 設定例は README の「動作確認方法」を参照。
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

fun localProperty(name: String, environmentName: String): String =
    localProperties.getProperty(name)?.trim().orEmpty()
        .ifEmpty { System.getenv(environmentName)?.trim().orEmpty() }

val zaicoApiToken = localProperty("zaico.api.token", "ZAICO_API_TOKEN")
val zaicoCompanyId = localProperty("zaico.company.id", "ZAICO_COMPANY_ID")
    .toIntOrNull() ?: 0

android {
    namespace = "jp.co.zaico.codingtest"
    compileSdk = 35

    defaultConfig {
        applicationId = "jp.co.zaico.codingtest"
        minSdk = 28
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField(
            "String",
            "ZAICO_API_TOKEN",
            "\"${zaicoApiToken.replace("\\", "\\\\").replace("\"", "\\\"")}\"",
        )
        buildConfigField("int", "ZAICO_COMPANY_ID", zaicoCompanyId.toString())
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.navigation.fragment.ktx)
    implementation(libs.androidx.navigation.ui.ktx)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.android)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.ktor.client.mock)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
