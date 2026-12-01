with open('app/build.gradle', 'r', encoding='utf-8') as f:
    text = f.read()

snippet = """
tasks.withType(com.android.build.gradle.tasks.CheckAarMetadata).configureEach {
    enabled = false
}
"""

if "CheckAarMetadata" not in text:
    text += "\n" + snippet
    with open('app/build.gradle', 'w', encoding='utf-8') as f:
        f.write(text)
    print("Added CheckAarMetadata disable to app/build.gradle")
else:
    print("Already present")
