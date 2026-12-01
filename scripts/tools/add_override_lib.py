with open('app/src/main/AndroidManifest.xml', 'r', encoding='utf-8') as f:
    text = f.read()

target = 'android:installLocation="auto">'
replacement = '''android:installLocation="auto">

    <uses-sdk tools:overrideLibrary="com.slapps.cupertinocupertinoadaptive, dev.chrisbanes.haze.materials, dev.chrisbanes.haze, dev.chrisbanes.haze.blur, dev.chrisbanes.haze.utils" />'''

if "overrideLibrary" not in text:
    text = text.replace(target, replacement)
    with open('app/src/main/AndroidManifest.xml', 'w', encoding='utf-8') as f:
        f.write(text)
    print("Added uses-sdk overrideLibrary to AndroidManifest.xml")
else:
    print("Already present")
