with open('gradle/libs.versions.toml', 'r', encoding='utf-8') as f:
    text = f.read()

text = text.replace(
    'cupertino-adaptive = "0.1.0-alpha04"',
    'cupertino-adaptive = "2.0.7"'
)
text = text.replace(
    'cupertino-adaptive = { module = "io.github.alexzhirkevich:cupertino-adaptive", version.ref = "cupertino-adaptive" }',
    'cupertino-adaptive = { module = "io.github.schott12521:cupertino-adaptive", version.ref = "cupertino-adaptive" }'
)

with open('gradle/libs.versions.toml', 'w', encoding='utf-8') as f:
    f.write(text)

print("Updated libs.versions.toml for schott12521:cupertino-adaptive:2.0.7")
