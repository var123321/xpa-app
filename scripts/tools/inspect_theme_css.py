import re
import sys

with open('app/src/main/html/homepage.html', 'r', encoding='utf-8') as f:
    html = f.read()

# Let's inspect all [data-theme=...] blocks
theme_blocks = re.findall(r'(body\[data-theme="[^"]+"\]\s*\{[^}]+\})', html)
for block in theme_blocks:
    print("--- THEME BLOCK ---")
    print(block[:300])

# Let's check community packs (.cp-...) color properties
print("\n--- CP TEXT COLORS ---")
cp_colors = re.findall(r'(\.cp-[a-zA-Z0-9_-]+\s*\{[^}]*color:[^;]+;[^}]*\})', html)
for c in cp_colors[:15]:
    print(c)
