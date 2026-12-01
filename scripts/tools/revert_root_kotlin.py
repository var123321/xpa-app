with open('build.gradle', 'r', encoding='utf-8') as f:
    text = f.read()

text = text.replace("ext.kotlinVersion = '2.4.20'", "ext.kotlinVersion = '2.2.10'")
text = text.replace("'com.google.devtools.ksp:com.google.devtools.ksp.gradle.plugin:2.3.12'", "'com.google.devtools.ksp:com.google.devtools.ksp.gradle.plugin:2.2.10-2.0.2'")

with open('build.gradle', 'w', encoding='utf-8') as f:
    f.write(text)

print("Reverted root build.gradle to Kotlin 2.2.10")
