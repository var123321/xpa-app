with open('app/build.gradle', 'r', encoding='utf-8') as f:
    text = f.read()

dep = "    kapt 'org.jetbrains.kotlin:kotlin-metadata-jvm:2.4.20'\n"
if "kotlin-metadata-jvm:2.4.20" not in text:
    text = text.replace("dependencies {", "dependencies {\n" + dep)

res_force = """
configurations.matching { it.name.toLowerCase().contains('kapt') }.configureEach {
    resolutionStrategy {
        force 'org.jetbrains.kotlin:kotlin-metadata-jvm:2.4.20'
    }
}
"""

if "contains('kapt')" not in text:
    text += "\n" + res_force

with open('app/build.gradle', 'w', encoding='utf-8') as f:
    f.write(text)

print("Added kotlin-metadata-jvm:2.4.20 to kapt configuration")
