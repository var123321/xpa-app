with open('app/build.gradle', 'r', encoding='utf-8') as f:
    text = f.read()

text = text.replace(
    'tasks.withType(com.android.build.gradle.tasks.CheckAarMetadata).configureEach {',
    'tasks.matching { it.name.contains("AarMetadata") }.configureEach {'
)

with open('app/build.gradle', 'w', encoding='utf-8') as f:
    f.write(text)

print("Fixed AarMetadata task rule in app/build.gradle")
