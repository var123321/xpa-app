with open('gradle/libs.versions.toml', 'r', encoding='utf-8') as f:
    text = f.read()

text = text.replace('minSdk = "21"', 'minSdk = "23"')
text = text.replace('min_sdk_version = "21"', 'min_sdk_version = "23"')

with open('gradle/libs.versions.toml', 'w', encoding='utf-8') as f:
    f.write(text)

print("Updated minSdk to 23 in gradle/libs.versions.toml")
