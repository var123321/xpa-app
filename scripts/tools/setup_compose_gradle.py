import sys

with open('app/build.gradle', 'r', encoding='utf-8') as f:
    content = f.read()

if "id 'org.jetbrains.kotlin.plugin.compose'" not in content:
    content = content.replace(
        "id 'kotlin-android'",
        "id 'kotlin-android'\n    id 'org.jetbrains.kotlin.plugin.compose'"
    )

if "compose = true" not in content and "compose true" not in content:
    content = content.replace(
        "buildFeatures {",
        "buildFeatures {\n        compose = true"
    )

dep_marker = "// Multi DEX is needed"
compose_deps = """    // Compose BOM & UI
    def composeBom = platform('androidx.compose:compose-bom:2024.10.01')
    implementation composeBom
    implementation 'androidx.compose.ui:ui'
    implementation 'androidx.compose.ui:ui-graphics'
    implementation 'androidx.compose.ui:ui-tooling-preview'
    implementation 'androidx.compose.foundation:foundation'
    implementation 'androidx.compose.material3:material3'
    implementation 'androidx.activity:activity-compose:1.9.3'

    // iOS controls + spring mechanics
    implementation libs.cupertino.adaptive

    // Haze 2.0.1
    implementation libs.haze
    implementation libs.haze.blur
    implementation libs.haze.blur.materials

    // Coil
    implementation 'io.coil-kt:coil-compose:2.7.0'

"""

if "androidx.compose:compose-bom" not in content:
    content = content.replace(
        dep_marker,
        compose_deps + dep_marker
    )

with open('app/build.gradle', 'w', encoding='utf-8') as f:
    f.write(content)

print("Setup Compose in app/build.gradle successfully.")
