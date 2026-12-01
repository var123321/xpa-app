import re

path = r'app/src/main/html/homepage.html'

with open(path, 'r', encoding='utf-8') as f:
    content = f.read()

# Replace :root definition
root_old_pattern = re.compile(r':root\s*\{\s*/\*\s*Paper[^\}]+\}', re.MULTILINE)

comet_root = """:root {
            /* Comet — deep navy to purple, cyan accent, glass cards (default) */
            --bg-color: #090A14;
            --surface-color: rgba(255, 255, 255, 0.07);
            --card-bg: rgba(255, 255, 255, 0.08);
            --card-hover: rgba(255, 255, 255, 0.13);
            --text-color: rgba(255, 255, 255, 0.85);
            --text-muted: rgba(255, 255, 255, 0.55);
            --accent-color: #00E5FF;
            --accent-hover: #33EEFF;
            --accent-light: rgba(0, 229, 255, 0.18);
            --border-color: rgba(255, 255, 255, 0.08);
            --shadow-sm: 0 1px 3px rgba(0, 0, 0, 0.6);
            --shadow-md: 0 4px 12px rgba(0, 0, 0, 0.7);
            --shadow-lg: 0 12px 28px rgba(0, 0, 0, 0.85);
            --radius-sm: 12px;
            --radius-md: 16px;
            --radius-lg: 24px;
            --radius-pill: 9999px;
            --font-main: -apple-system, BlinkMacSystemFont, 'SF Pro Display', 'Inter', sans-serif;
            --font-handwriting: -apple-system, BlinkMacSystemFont, 'SF Pro Display', 'Inter', sans-serif;
            --cp-ink: rgba(255, 255, 255, 0.85);
            --cp-ink-fg: #090A14;
            --cp-glass: rgba(255, 255, 255, 0.08);
        }

        /* Paper — cream paper, black ink, mint accent */
        body[data-theme="Paper"] {
            --bg-color: #F5F4F0;
            --surface-color: #FFFDFA;
            --card-bg: #FFFDFA;
            --card-hover: #EDFBF4;
            --text-color: #1A1714;
            --text-muted: #5A5750;
            --accent-color: #0B6B4F;
            --accent-hover: #084F3A;
            --accent-light: rgba(153, 255, 204, 0.45);
            --border-color: rgba(26, 23, 20, 0.88);
            --shadow-sm: 0 1px 2px rgba(0, 0, 0, 0.05), 0 2px 5px rgba(0, 0, 0, 0.04);
            --shadow-md: 0 2px 4px rgba(0, 0, 0, 0.04), 0 8px 18px -2px rgba(0, 0, 0, 0.08);
            --shadow-lg: 0 4px 8px rgba(0, 0, 0, 0.04), 0 16px 32px -4px rgba(0, 0, 0, 0.12);
            --font-main: 'Inter', -apple-system, BlinkMacSystemFont, sans-serif;
            --font-handwriting: 'DM Serif Display', Georgia, serif;
            --cp-ink: #16131D;
            --cp-ink-fg: #F5F3EE;
            --cp-glass: rgba(255,255,255,.70);
        }"""

if root_old_pattern.search(content):
    content = root_old_pattern.sub(comet_root, content, count=1)
    print("Replaced :root with Comet definition!")
else:
    print("Could not find old :root pattern!")

# Also ensure body tag default is Comet
content = content.replace('<body data-theme="Paper">', '<body data-theme="Comet">')

# Also ensure default body background is Comet radial gradient
body_style_old = """        body {
            background-color: var(--bg-color);
            color: var(--text-color);"""

body_style_new = """        body {
            background: radial-gradient(ellipse at 50% 20%, #1E143E 0%, #0C0E1E 50%, #080912 100%) !important;
            background-color: var(--bg-color);
            color: var(--text-color);"""

if body_style_old in content:
    content = content.replace(body_style_old, body_style_new, 1)
    print("Replaced body style background!")
else:
    print("body style pattern not found as exact string")

with open(path, 'w', encoding='utf-8') as f:
    f.write(content)

print("Homepage updated successfully.")
