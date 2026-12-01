import xml.etree.ElementTree as ET
import glob

files = [
    r"app\src\main\res\values\styles.xml",
    r"app\src\main\res\values\colors.xml",
    r"app\src\main\res\values-night\colors.xml",
    r"app\src\main\res\drawable\ic_splash_icon.xml"
]

for f in files:
    try:
        ET.parse(f)
        print(f"VALID XML: {f}")
    except Exception as e:
        print(f"INVALID XML in {f}: {e}")
