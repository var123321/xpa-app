with open('app/build.gradle', 'r', encoding='utf-8') as f:
    text = f.read()

text = text.replace("details.useVersion '2.4.20'", "details.useVersion '2.2.10'")

kapt_config = """
kapt {
    correctErrorTypes = true
    arguments {
        arg("dagger.hilt.disableModulesHaveInstallInCheck", "true")
    }
}

tasks.withType(org.jetbrains.kotlin.gradle.tasks.KotlinCompile).configureEach {
    kotlinOptions {
        freeCompilerArgs += ["-Xskip-metadata-version-check", "-Xskip-prerelease-check"]
    }
}
"""

if "-Xskip-metadata-version-check" not in text:
    text += "\n" + kapt_config
    with open('app/build.gradle', 'w', encoding='utf-8') as f:
        f.write(text)
    print("Added kapt config and -Xskip-metadata-version-check to app/build.gradle")
else:
    print("Already present")
