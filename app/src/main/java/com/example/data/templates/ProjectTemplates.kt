package com.example.data.templates

import com.example.model.ProjectCategory

object ProjectTemplates {

    fun generateProjectFiles(
        appName: String,
        packageName: String,
        category: ProjectCategory
    ): Map<String, String> {
        val pkgPath = packageName.replace('.', '/')
        val commonFiles = linkedMapOf(
            "settings.gradle.kts" to """
                rootProject.name = "$appName"
                include(":app")
            """.trimIndent(),
            "app/build.gradle.kts" to """
                plugins {
                    id("com.android.application")
                    id("org.jetbrains.kotlin.android")
                }

                android {
                    namespace = "$packageName"
                    compileSdk = 36

                    defaultConfig {
                        applicationId = "$packageName"
                        minSdk = 24
                        targetSdk = 36
                        versionCode = 1
                        versionName = "1.0.0"
                    }

                    buildTypes {
                        release {
                            isMinifyEnabled = false
                        }
                    }
                }
            """.trimIndent(),
            "app/src/main/AndroidManifest.xml" to buildManifest(category),
            "app/src/main/res/values/strings.xml" to """
                <resources>
                    <string name="app_name">$appName</string>
                    <string name="status_ready">Ready</string>
                </resources>
            """.trimIndent(),
            "app/src/main/res/values/colors.xml" to """
                <resources>
                    <color name="colorPrimary">#38BDF8</color>
                    <color name="colorAccent">#3FB950</color>
                    <color name="colorBackground">#0D1117</color>
                    <color name="colorSurface">#161B22</color>
                    <color name="colorText">#F0F6FC</color>
                </resources>
            """.trimIndent()
        )

        val specificFiles = when (category) {
            ProjectCategory.CALCULATOR -> AppTemplatesPart1.calculator(appName, packageName, pkgPath)
            ProjectCategory.MUSIC_PLAYER -> AppTemplatesPart1.musicPlayer(appName, packageName, pkgPath)
            ProjectCategory.VIDEO_PLAYER -> AppTemplatesPart1.videoPlayer(appName, packageName, pkgPath)
            ProjectCategory.BROWSER -> AppTemplatesPart1.browser(appName, packageName, pkgPath)
            ProjectCategory.SOCIAL_MEDIA -> AppTemplatesPart2.socialMedia(appName, packageName, pkgPath)
            ProjectCategory.EDUCATIONAL -> AppTemplatesPart2.educational(appName, packageName, pkgPath)
            ProjectCategory.UTILITY -> AppTemplatesPart2.utility(appName, packageName, pkgPath)
            ProjectCategory.CUSTOM_APP -> AppTemplatesPart2.customApp(appName, packageName, pkgPath)
            ProjectCategory.GAME_2D -> GameTemplatesPart1.game2D(appName, packageName, pkgPath)
            ProjectCategory.GAME_3D -> GameTemplatesPart1.game3D(appName, packageName, pkgPath)
            ProjectCategory.GAME_RACING -> GameTemplatesPart1.racingGame(appName, packageName, pkgPath)
            ProjectCategory.GAME_CAR -> GameTemplatesPart1.carDriftGame(appName, packageName, pkgPath)
            ProjectCategory.GAME_ADVENTURE -> GameTemplatesPart2.adventureGame(appName, packageName, pkgPath)
            ProjectCategory.GAME_PLATFORMER -> GameTemplatesPart2.platformerGame(appName, packageName, pkgPath)
            ProjectCategory.GAME_SIMULATION -> GameTemplatesPart2.simulationGame(appName, packageName, pkgPath)
            ProjectCategory.CUSTOM_GAME -> GameTemplatesPart2.customGame(appName, packageName, pkgPath)
        }

        commonFiles.putAll(specificFiles)
        return commonFiles
    }

    private fun buildManifest(category: ProjectCategory): String {
        val internetLine = if (category == ProjectCategory.BROWSER || category == ProjectCategory.SOCIAL_MEDIA) {
            "\n    <uses-permission android:name=\"android.permission.INTERNET\" />"
        } else {
            ""
        }
        return buildString {
            appendLine("<?xml version=\"1.0\" encoding=\"utf-8\"?>")
            appendLine("<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\">$internetLine")
            appendLine("    <application")
            appendLine("        android:allowBackup=\"true\"")
            appendLine("        android:label=\"@string/app_name\"")
            appendLine("        android:usesCleartextTraffic=\"true\">")
            appendLine("        <activity")
            appendLine("            android:name=\".MainActivity\"")
            appendLine("            android:exported=\"true\">")
            appendLine("            <intent-filter>")
            appendLine("                <action android:name=\"android.intent.action.MAIN\" />")
            appendLine("                <category android:name=\"android.intent.category.LAUNCHER\" />")
            appendLine("            </intent-filter>")
            appendLine("        </activity>")
            appendLine("    </application>")
            append("</manifest>")
        }
    }
}
