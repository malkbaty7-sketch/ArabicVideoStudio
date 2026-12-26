import java.awt.RenderingHints
import java.awt.geom.Ellipse2D
import java.awt.image.BufferedImage
import java.io.File
import java.util.Base64
import javax.imageio.ImageIO
import kotlin.math.min

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.arabicvideostudio.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.arabicvideostudio.app"
        minSdk = 26
        targetSdk = 35
        // 1.2: keep only Arabic/English resources from libraries.
        resourceConfigurations += listOf("ar", "en")
        versionCode = 67
        versionName = "5.6.0"
    }

    buildTypes {
        release {
            // 1.2: R8 code shrinking + resource shrinking for the
            // release build only; debug APK (current delivery) unchanged.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    // 4.1.5: launcher icon PNGs are generated at build time from the
    // Base64 source in app/icon (the GitHub connector used for pushes
    // accepts UTF-8 text only, so binary PNGs cannot be committed).
    sourceSets {
        getByName("main") {
            res.srcDirs("src/main/res", "build/generated/res/launcherIcons")
        }
    }
}


// 4.1.5: decode محمد's chosen icon and generate every launcher density:
// adaptive foreground (108dp), legacy (48dp) and round (48dp),
// mdpi through xxxhdpi, with the artwork inset kept inside the
// adaptive-icon safe zone.
val launcherIconSource = layout.projectDirectory.file("icon/app-icon-source.jpg.b64")
val generatedLauncherRes = layout.buildDirectory.dir("generated/res/launcherIcons")
val generateLauncherIcons by tasks.registering {
    inputs.file(launcherIconSource)
    outputs.dir(generatedLauncherRes)
    doLast {
        val bytes = Base64.getMimeDecoder().decode(launcherIconSource.asFile.readText())
        val decoded = ImageIO.read(bytes.inputStream())
            ?: error("Could not decode launcher icon source")
        val side = min(decoded.width, decoded.height)
        val full = decoded.getSubimage(
            (decoded.width - side) / 2, (decoded.height - side) / 2, side, side
        )
        val inset = (side * 0.105).toInt()
        val inner = full.getSubimage(inset, inset, side - 2 * inset, side - 2 * inset)

        fun scaled(image: BufferedImage, size: Int, round: Boolean = false): BufferedImage {
            val out = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
            val g = out.createGraphics()
            g.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR
            )
            if (round) {
                g.clip = Ellipse2D.Float(0f, 0f, size.toFloat(), size.toFloat())
            }
            g.drawImage(image, 0, 0, size, size, null)
            g.dispose()
            return out
        }

        fun write(image: BufferedImage, relativePath: String) {
            val file = File(generatedLauncherRes.get().asFile, relativePath)
            file.parentFile.mkdirs()
            check(ImageIO.write(image, "png", file)) { "Could not write $relativePath" }
        }

        val densities = mapOf(
            "mdpi" to 1.0, "hdpi" to 1.5, "xhdpi" to 2.0,
            "xxhdpi" to 3.0, "xxxhdpi" to 4.0
        )
        for ((density, scale) in densities) {
            val legacy = (48 * scale).toInt()
            val foreground = (108 * scale).toInt()
            write(scaled(full, legacy), "mipmap-$density/ic_launcher.png")
            write(scaled(inner, legacy, round = true), "mipmap-$density/ic_launcher_round.png")
            write(scaled(inner, foreground), "mipmap-$density/ic_launcher_foreground.png")
        }
    }
}
tasks.configureEach {
    if (name == "preBuild" || name.contains("Resources")) {
        dependsOn(generateLauncherIcons)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("androidx.media3:media3-common:1.9.0")
    implementation("androidx.media3:media3-transformer:1.9.0")
    implementation("androidx.media3:media3-effect:1.9.0")
    testImplementation("junit:junit:4.13.2")
    // Real org.json on the local unit-test classpath (the android.jar
    // stub throws "not mocked"); settings/projects JSON tests need it.
    testImplementation("org.json:json:20240303")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
