import re

with open('app/src/main/html/homepage.html', 'r', encoding='utf-8') as f:
    content = f.read()

replacements = {
    '${TITLE}': 'Home',
    '${backgroundColor}': '#121212',
    '${searchBarColor}': '#1e1e1e',
    '${searchBarTextColor}': '#ffffff',
    '${borderColor}': '#333333',
    '${accent}': '#007aff',
    '${search}': 'Search or enter address',
    '${IMAGE}': 'file:///android_asset/ic_logo.png',
    '${BASE_URL}': 'https://www.google.com/search?q='
}

for k, v in replacements.items():
    content = content.replace(k, v)

# Verify no left-over placeholders
unreplaced = re.findall(r'\$\{[A-Za-z0-9_]+\}', content)
print("Unreplaced placeholders:", unreplaced)
print("Content length:", len(content))

# Verify basic HTML structure
assert '<div id="sections_container">' in content
assert 'function search()' in content
assert 'function renderSections()' in content
print("Template verification SUCCESSFUL!")
