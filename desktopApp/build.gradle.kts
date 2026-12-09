import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    implementation(project(":shared"))

    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.kotlinx.coroutinesSwing)
    runtimeOnly(libs.slf4j.nop)

    implementation(libs.compose.uiToolingPreview)
}

compose.desktop {
    application {
        mainClass = "moe.asahinahotaru.twilight.light.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "moe.asahinahotaru.twilight.light"
            packageVersion = "1.0.0"
        }
    }
}

tasks.matching { it.name.contains("UberJar") }.configureEach {
    doLast {
        val signaturePattern = Regex("^META-INF/[^/]+\\.(SF|DSA|RSA|EC)$", RegexOption.IGNORE_CASE)
        outputs.files.files
            .filter { it.isFile && it.extension.equals("jar", ignoreCase = true) }
            .forEach { jarFile ->
                val tempJar = File(jarFile.parentFile, "${jarFile.name}.unsigned.tmp")
                ZipFile(jarFile).use { zipIn ->
                    ZipOutputStream(tempJar.outputStream().buffered()).use { zipOut ->
                        val entries = zipIn.entries()
                        while (entries.hasMoreElements()) {
                            val entry = entries.nextElement()
                            if (signaturePattern.matches(entry.name)) continue
                            val copied = ZipEntry(entry.name).apply {
                                time = entry.time
                            }
                            zipOut.putNextEntry(copied)
                            if (!entry.isDirectory) {
                                zipIn.getInputStream(entry).use { it.copyTo(zipOut) }
                            }
                            zipOut.closeEntry()
                        }
                    }
                }
                check(tempJar.renameTo(jarFile)) { "Failed to replace ${jarFile.absolutePath}" }
            }
    }
}
