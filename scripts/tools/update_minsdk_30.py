with open('gradle/libs.versions.toml', 'r', encoding='utf-8') as f:
    text = f.read()

text = text.replace('minSdk = "23"', 'minSdk = "30"')
text = text.replace('min_sdk_version = "23"', 'min_sdk_version = "30"')

with open('gradle/libs.versions.toml', 'w', encoding='utf-8') as f:
    f.write(text)

print("Updated minSdk to 30 in gradle/libs.versions.toml")
