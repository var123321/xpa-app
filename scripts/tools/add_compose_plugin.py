with open('build.gradle', 'r', encoding='utf-8') as f:
    text = f.read()

target = 'classpath "org.jetbrains.kotlin:kotlin-gradle-plugin:$kotlinVersion"'
replacement = 'classpath "org.jetbrains.kotlin:kotlin-gradle-plugin:$kotlinVersion"\n        classpath "org.jetbrains.kotlin:compose-compiler-gradle-plugin:$kotlinVersion"'

if 'compose-compiler-gradle-plugin' not in text:
    text = text.replace(target, replacement)
    with open('build.gradle', 'w', encoding='utf-8') as f:
        f.write(text)
    print("Added compose-compiler-gradle-plugin to root build.gradle")
else:
    print("Already present")
