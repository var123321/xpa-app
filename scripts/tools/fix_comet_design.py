import re
import sys

# 1. Update homepage.html
homepage_path = r'app/src/main/html/homepage.html'
with open(homepage_path, 'r', encoding='utf-8') as f:
    html = f.read()

# Fix hardcoded black text in community packs and browse screens
html = html.replace('color: #16131D;', 'color: var(--cp-ink);')
html = html.replace('color: black;', 'color: var(--text-color);')

# In .cp-feat, make sure text color and background are theme aware
cp_feat_fix = """.cp-feat {
            scroll-snap-align: center; flex: none; width: 84%; min-width: 260px; max-width: 360px;
            border-radius: 24px; padding: 18px; text-align: left; cursor: pointer;
            color: var(--text-color); position: relative; overflow: hidden;
            background: var(--surface-color);
            border: 1px solid var(--border-color); font-family: inherit;
            box-shadow: var(--shadow-sm);
            transition: transform .18s cubic-bezier(0.175, 0.885, 0.32, 1.275);
        }"""
html = re.sub(r'\.cp-feat\s*\{[^}]+\}', cp_feat_fix, html, count=1)

# In .cp-hero, make sure text color and background are theme aware
cp_hero_fix = """.cp-hero {
            border-radius: 24px; padding: 20px; position: relative; overflow: hidden;
            color: var(--text-color); background: var(--surface-color); border: 1px solid var(--border-color);
        }"""
html = re.sub(r'\.cp-hero\s*\{[^}]+\}', cp_hero_fix, html, count=1)

# In .cp-stat, make sure text color is theme aware
cp_stat_fix = """.cp-stat {
            border-radius: 12px; background: rgba(255,255,255,0.08); padding: 8px 10px;
            text-align: center; color: var(--text-color); min-width: 0;
            border: 1px solid var(--border-color);
        }"""
html = re.sub(r'\.cp-stat\s*\{[^}]+\}', cp_stat_fix, html, count=1)

# Ensure Comet typography is clean sans-serif (no serif font)
comet_theme_block = """/* ── Comet — Ultra-Premium iOS & Modern Browser Aesthetic ── */
        body[data-theme="Comet"],
        :root {
            --bg-color: #090A14;
            --surface-color: rgba(255, 255, 255, 0.06);
            --card-bg: rgba(255, 255, 255, 0.07);
            --card-hover: rgba(255, 255, 255, 0.12);
            --text-color: rgba(255, 255, 255, 0.88);
            --text-muted: rgba(255, 255, 255, 0.55);
            --accent-color: #00E5FF;
            --accent-hover: #33EEFF;
            --accent-light: rgba(0, 229, 255, 0.18);
            --border-color: rgba(255, 255, 255, 0.08);
            --shadow-sm: 0 2px 6px rgba(0, 0, 0, 0.4);
            --shadow-md: 0 6px 18px rgba(0, 0, 0, 0.6);
            --shadow-lg: 0 16px 36px rgba(0, 0, 0, 0.8);
            --radius-sm: 12px;
            --radius-md: 14px;
            --radius-lg: 20px;
            --radius-pill: 9999px;
            --font-main: -apple-system, BlinkMacSystemFont, 'SF Pro Display', 'Inter', 'Plus Jakarta Sans', sans-serif;
            --font-handwriting: -apple-system, BlinkMacSystemFont, 'SF Pro Display', 'Inter', 'Plus Jakarta Sans', sans-serif;
            --font-display-fraunces: -apple-system, BlinkMacSystemFont, 'SF Pro Display', 'Inter', 'Plus Jakarta Sans', sans-serif;
            --cp-ink: rgba(255, 255, 255, 0.90);
            --cp-ink-fg: #090A14;
            --cp-glass: rgba(255, 255, 255, 0.08);
            --cp-mint: #00E5FF;
        }

        body[data-theme="Comet"] {
            background: radial-gradient(ellipse at 50% 15%, #181135 0%, #0C0E1E 50%, #070810 100%) !important;
            color: var(--text-color);
        }

        /* Comet Glass Cards with iOS Spring Physics */
        body[data-theme="Comet"] .site-card,
        body[data-theme="Comet"] .card-nameplate,
        body[data-theme="Comet"] .pack-card,
        body[data-theme="Comet"] .sk-box,
        body[data-theme="Comet"] .protection-card,
        body[data-theme="Comet"] .tips-card {
            background: rgba(255, 255, 255, 0.06) !important;
            border: 1px solid rgba(255, 255, 255, 0.08) !important;
            backdrop-filter: blur(20px);
            -webkit-backdrop-filter: blur(20px);
            border-radius: 14px !important;
        }

        body[data-theme="Comet"] .site-card {
            transition: transform 0.15s cubic-bezier(0.175, 0.885, 0.32, 1.275);
        }

        body[data-theme="Comet"] .site-card:active {
            transform: scale(0.97) !important;
        }

        body[data-theme="Comet"] .card-nameplate {
            background: rgba(15, 17, 30, 0.85) !important;
            border-top: 1px solid rgba(255, 255, 255, 0.08) !important;
        }

        body[data-theme="Comet"] .card-title {
            color: rgba(255, 255, 255, 0.90) !important;
            font-family: var(--font-main) !important;
            font-weight: 600 !important;
        }

        body[data-theme="Comet"] .card-url {
            color: rgba(255, 255, 255, 0.50) !important;
        }

        body[data-theme="Comet"] .metric-box {
            background: rgba(255, 255, 255, 0.06) !important;
            border: 1px solid rgba(255, 255, 255, 0.08) !important;
            color: rgba(255, 255, 255, 0.88) !important;
            border-radius: 12px !important;
        }

        body[data-theme="Comet"] .metric-label,
        body[data-theme="Comet"] .metric-value {
            color: rgba(255, 255, 255, 0.88) !important;
        }

        body[data-theme="Comet"] .group-title,
        body[data-theme="Comet"] .section-title,
        body[data-theme="Comet"] h1, 
        body[data-theme="Comet"] h2, 
        body[data-theme="Comet"] h3 {
            font-family: var(--font-main) !important;
            color: rgba(255, 255, 255, 0.95) !important;
            font-weight: 700 !important;
            letter-spacing: -0.3px !important;
        }

        /* Cyan accent badges */
        body[data-theme="Comet"] .group-count {
            background: rgba(0, 229, 255, 0.15) !important;
            color: #00E5FF !important;
            border: 1px solid rgba(0, 229, 255, 0.3) !important;
            border-radius: 9999px !important;
        }"""

# Replace Comet block
html = re.sub(r'/\* ── Comet — deep navy/purple[^\}]+\}(?:\s*body\[data-theme="Comet"\][^}]+})*', comet_theme_block, html, count=1)

with open(homepage_path, 'w', encoding='utf-8') as f:
    f.write(html)

print("homepage.html updated with ultra-premium Comet styling & fixed browse text!")
