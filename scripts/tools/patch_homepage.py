"""Patch homepage.html: add Comet to theme picker, fix localStorage fallback."""
import re, sys

sys.stdout.reconfigure(encoding='utf-8')

path = r'app/src/main/html/homepage.html'

with open(path, 'r', encoding='utf-8') as f:
    src = f.read()

# 1. Fix localStorage fallback  Paper -> Comet
src = src.replace(
    "localStorage.getItem('apex_theme') || 'Paper'",
    "localStorage.getItem('apex_theme') || 'Comet'"
)

# 2. Inject Comet button before Paper in theme picker
old = "onclick=\"setTheme('Paper')\">Paper (default)</button>"
new = ("onclick=\"setTheme('Comet')\">✦ Comet</button>\n"
       "                    <button class=\"btn-secondary\" "
       "onclick=\"setTheme('Paper')\">Paper (default)</button>")
if old in src:
    src = src.replace(old, new, 1)
    print("✓ Added Comet button to theme picker")
else:
    print("⚠ Could not find Paper button to insert Comet before")

with open(path, 'w', encoding='utf-8') as f:
    f.write(src)

# Verify
comet_btn = "setTheme('Comet')" in src
fallback = "|| 'Comet'" in src
print(f"✓ Comet button present: {comet_btn}")
print(f"✓ localStorage fallback is Comet: {fallback}")
