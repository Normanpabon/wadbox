/** Llave de subida a Play: `wadbox.upload.*` en ~/.gradle/gradle.properties, nunca en el repo. */
fun llaveSubida(nombre: String): String? = providers.gradleProperty("wadbox.upload.$nombre").orNull

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// El motor nativo es opcional (ADR 0018): primero tools/compilar-motor.sh, luego -Pwadbox.motor.
// Sin la propiedad, la build y la CI no necesitan NDK.
val conMotor = providers.gradleProperty("wadbox.motor").isPresent

android {
    namespace = "co.qroti.wadbox"
    compileSdk = 37

    defaultConfig {
        applicationId = "co.qroti.wadbox"
        minSdk = 26
        targetSdk = 36
        versionCode = 200
        versionName = "0.2.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        val archivo = llaveSubida("storeFile")
        if (archivo != null) {
            create("subida") {
                storeFile = file(archivo)
                storePassword = llaveSubida("storePassword")
                keyAlias = llaveSubida("keyAlias")
                keyPassword = llaveSubida("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // Sin llave configurada el AAB sale sin firmar (sirve para revisar R8, no para Play)
            signingConfig = signingConfigs.findByName("subida")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // SDL llama a sus clases Java desde C: R8 no puede renombrarlas
            if (conMotor) proguardFile("src/motor/proguard-sdl.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    sourceSets.getByName("main") {
        kotlin.directories.add(if (conMotor) "src/motor/kotlin" else "src/sinMotor/kotlin")
    }
    if (conMotor) {
        ndkVersion = "29.0.14206865"
        defaultConfig.ndk.abiFilters.add("arm64-v8a")
        sourceSets.getByName("main") {
            // SDLActivity y compañía, de las mismas fuentes que libSDL2.so
            java.directories.add("native/fuentes/sdl2/android-project/app/src/main/java")
            jniLibs.directories.add("native/build/jniLibs")
            assets.directories.add("native/build/assets")
        }
        listOf("debug", "release").forEach { variante ->
            sourceSets.getByName(variante) {
                manifest.srcFile("src/motor/AndroidManifest.xml")
                res.directories.add("src/motor/res")
            }
        }
    }
    buildFeatures {
        compose = true
    }
    lint {
        error += "HardcodedText"
    }
    testOptions.unitTests {
        isIncludeAndroidResources = true
        all {
            // ./gradlew :apps:doom:testDebugUnitTest -Pcapturas  → PNG en apps/doom/build/capturas
            it.systemProperty("capturas", providers.gradleProperty("capturas").isPresent.toString())
            it.jvmArgs(
                "--add-opens=java.base/java.io=ALL-UNNAMED",
                "--add-exports=java.base/jdk.internal.access=ALL-UNNAMED",
            )
        }
    }
}

// Los IWAD de Freedoom no van en el repo (29 MB cada uno): la tarea los trae del release
// oficial con checksum verificado, solo si faltan.
if (conMotor) {
    val verificarMotor = tasks.register("verificarMotor") {
        val motor = file("native/build/jniLibs/arm64-v8a/libmain.so")
        doLast { check(motor.isFile) { "Falta el motor: ejecuta apps/doom/tools/compilar-motor.sh" } }
    }
    tasks.matching { it.name == "preBuild" }.configureEach { dependsOn(verificarMotor) }
}

// Un AAB sin motor no ejecuta juegos: no puede llegar a Play
if (!conMotor) {
    tasks.matching { it.name == "packageReleaseBundle" }.configureEach {
        doFirst { error("El AAB de Wadbox necesita el motor: añade -Pwadbox.motor") }
    }
}

val descargarFreedoom = tasks.register("descargarFreedoom") {
    val script = file("tools/descargar-freedoom.py").absolutePath
    val wads = listOf("freedoom1.wad", "freedoom2.wad").map { file("src/main/assets/$it") }
    outputs.files(wads)
    onlyIf { wads.any { !it.exists() } }
    doLast {
        val proceso = ProcessBuilder("python3", script)
            .inheritIO()
            .start()
        val codigo = proceso.waitFor()
        check(codigo == 0) { "descargar-freedoom.py terminó con código $codigo" }
    }
}

tasks.matching { it.name == "preBuild" }.configureEach { dependsOn(descargarFreedoom) }

dependencies {
    implementation(project(":apps:doom:engine"))
    implementation(project(":core:ui"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
