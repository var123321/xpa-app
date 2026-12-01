"""Slim the BottomToolbar compact pill and full bar sizes."""
import pathlib, re, sys

toolbar = pathlib.Path(
    r"app/src/main/java/apex/browser/ui/ios/toolbar/BottomToolbar.kt"
)
text = toolbar.read_text(encoding="utf-8")

# Compact pill: width 210->175, height 36->30, radius 18->15
# Full bar: height 54->50, radius 28->25
# Search: height 52->50, radius unchanged

old = (
    "        isCompact && !isHomePage -> 210.dp\n"
    "        else -> minOf(maxBarWidth, 600.dp)\n"
    "    }\n"
    "    val targetHeight = when {\n"
    "        isSearchMode -> 52.dp\n"
    "        isCompact && !isHomePage -> 36.dp\n"
    "        else -> 54.dp\n"
    "    }\n"
    "    val targetRadius = when {\n"
    "        isSearchMode -> 16.dp\n"
    "        isCompact && !isHomePage -> 18.dp\n"
    "        else -> 28.dp\n"
    "    }"
)
new = (
    "        isCompact && !isHomePage -> 175.dp\n"
    "        else -> minOf(maxBarWidth, 600.dp)\n"
    "    }\n"
    "    val targetHeight = when {\n"
    "        isSearchMode -> 50.dp\n"
    "        isCompact && !isHomePage -> 30.dp\n"
    "        else -> 50.dp\n"
    "    }\n"
    "    val targetRadius = when {\n"
    "        isSearchMode -> 16.dp\n"
    "        isCompact && !isHomePage -> 15.dp\n"
    "        else -> 25.dp\n"
    "    }"
)

# Normalise line endings for comparison
text_n = text.replace("\r\n", "\n")
old_n = old.replace("\r\n", "\n")
new_n = new.replace("\r\n", "\n")

if old_n not in text_n:
    print("ERROR: could not find target block. Printing context around targetWidth:")
    idx = text_n.find("targetWidth")
    print(text_n[max(0, idx-50):idx+400])
    sys.exit(1)

text_n = text_n.replace(old_n, new_n, 1)
toolbar.write_text(text_n, encoding="utf-8")
print("OK: toolbar sizes patched")
