import re

with open('app/src/main/html/homepage.html', 'r', encoding='utf-8') as f:
    lines = f.readlines()

print("Checking lines 1980 to 2560 for hardcoded dark colors...")
for idx in range(1980, min(2560, len(lines))):
    line = lines[idx]
    if re.search(r'color:\s*(#[0-9a-fA-F]{3,6}|rgba?\(0|black)', line):
        print(f"{idx+1}: {line.strip()}")
