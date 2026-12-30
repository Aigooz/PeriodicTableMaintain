plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val generatedUserDocumentAssets = layout.buildDirectory.dir("generated/userDocumentAssets")
val generateUserDocumentAssets = tasks.register<Copy>("generateUserDocumentAssets") {
    from(rootProject.file("THIRD_PARTY_NOTICES.md"))
    from(rootProject.file("ISOTOPE_AUDIT.md"))
    into(generatedUserDocumentAssets)
}

// ---------------------------------------------------------------------------
// Semantic Versioning (single source of truth)
// versionName MUST be MAJOR.MINOR.PATCH using digits only (e.g. 1.2.3).
// The build fails fast for anything else. Bump it with scripts/bump-version.ps1
// and read VERSIONING.md. The Debug variant is told apart by its ".debug"
// package id + debug APK asset name, not by mangling the version string.
// ---------------------------------------------------------------------------
val appVersionCode = 14
val appVersionName = "2.2.0"
val semVerPattern = Regex("""^(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)$""")

fun requireSemanticVersion(version: String) {
    if (!semVerPattern.matches(version)) {
        throw GradleException(
            "版本号 '$version' 不符合语义化版本 (Semantic Versioning) 规范：" +
                "必须是 主版本.次版本.修订号，且只含数字，例如 1.2.3。" +
                "请使用 scripts/bump-version.ps1 升级版本，详见 VERSIONING.md。",
        )
    }
}

requireSemanticVersion(appVersionName)

tasks.register("verifySemanticVersion") {
    group = "verification"
    description = "校验 versionName 是否为 Semantic Versioning（主.次.修订）。"
    doLast {
        requireSemanticVersion(appVersionName)
        logger.lifecycle("Semantic version OK: $appVersionName (versionCode $appVersionCode)")
    }
}

android {
    namespace = "io.github.periodictable.maintain"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "io.github.periodictable.maintain"
        minSdk = 23
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
        buildConfigField("String", "APP_SEMVER", "\"$appVersionName\"")
        buildConfigField("String", "UPDATE_REPOSITORY_OWNER", "\"Aigooz\"")
        buildConfigField("String", "UPDATE_REPOSITORY_NAME", "\"PeriodicTableMaintain\"")
        buildConfigField(
            "String",
            "UPDATE_LATEST_RELEASE_API",
            "\"https://api.github.com/repos/Aigooz/PeriodicTableMaintain/releases/latest\"",
        )
        buildConfigField(
            "String",
            "UPDATE_REPOSITORY_URL",
            "\"https://github.com/Aigooz/PeriodicTableMaintain\"",
        )
        buildConfigField(
            "String",
            "UPDATE_RELEASES_URL",
            "\"https://github.com/Aigooz/PeriodicTableMaintain/releases\"",
        )
        buildConfigField("String", "UPDATE_LATEST_RELEASE_API_MIRROR", "\"\"")
        buildConfigField("String", "UPDATE_MIRROR_HOST", "\"\"")
        buildConfigField("String", "UPDATE_MANIFEST_ASSET_NAME", "\"update.json\"")
        buildConfigField("String", "UPDATE_APK_ASSET_NAME", "\"periodic-table-maintain.apk\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            buildConfigField(
                "String",
                "UPDATE_APK_ASSET_NAME",
                "\"periodic-table-maintain-debug.apk\"",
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
        compose = true
        buildConfig = true
    }

    sourceSets {
        getByName("main").assets.srcDir(generatedUserDocumentAssets)
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.all {
            it.jvmArgs("-Dfile.encoding=UTF-8")
        }
    }

}

tasks.named("preBuild").configure {
    dependsOn(generateUserDocumentAssets)
}

// Kotlin 2.0 writes unit-test classes under build/tmp/kotlin-classes, while AGP 8.7
// cannot load that directory from the JVM test worker in this Windows project path.
val kotlinUnitTestJars = listOf("Debug", "Release").associateWith { variant ->
    val lowerVariant = variant.replaceFirstChar { it.lowercase() }
    tasks.register<Jar>(
        "package${variant}KotlinUnitTestClasses",
    ) {
        dependsOn("compile${variant}UnitTestKotlin")
        from(layout.buildDirectory.dir("tmp/kotlin-classes/${lowerVariant}"))
        from(layout.buildDirectory.dir("tmp/kotlin-classes/${lowerVariant}UnitTest"))
        destinationDirectory.set(
            file(System.getProperty("java.io.tmpdir")).resolve("PeriodicTableMaintain-unit-tests"),
        )
        archiveFileName.set("${lowerVariant}UnitTest.jar")
    }
}

tasks.withType<org.gradle.api.tasks.testing.Test>().matching {
    it.name.startsWith("test") && it.name.endsWith("UnitTest")
}.configureEach {
    val variant = name.removePrefix("test").removeSuffix("UnitTest")
    val packageKotlinUnitTestClasses = kotlinUnitTestJars.getValue(variant)
    dependsOn(packageKotlinUnitTestClasses)
}

gradle.taskGraph.whenReady {
    allTasks
        .filterIsInstance<org.gradle.api.tasks.testing.Test>()
        .filter { it.name.startsWith("test") && it.name.endsWith("UnitTest") }
        .forEach { testTask ->
            val variant = testTask.name.removePrefix("test").removeSuffix("UnitTest")
            testTask.classpath = files(kotlinUnitTestJars.getValue(variant)) + testTask.classpath
        }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)
    androidTestImplementation("androidx.test:core:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test:rules:1.7.0")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")

    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.compose.ui:ui:1.7.6")
    implementation("androidx.compose.ui:ui-tooling-preview:1.7.6")
    implementation("androidx.compose.foundation:foundation:1.7.6")
    implementation("androidx.compose.material3:material3:1.3.1")
    implementation("androidx.compose.material:material-icons-extended:1.7.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-savedstate:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.google.code.gson:gson:2.11.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("com.google.code.gson:gson:2.11.0")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
}
