import xml.etree.ElementTree as ET
import os

errs = []
for root, dirs, files in os.walk(r"app\src"):
    for f in files:
        if f.endswith(".xml"):
            p = os.path.join(root, f)
            try:
                ET.parse(p)
            except Exception as e:
                errs.append((p, str(e)))

print(f"Total errors: {len(errs)}")
for p, e in errs:
    print(f"ERROR in {p}: {e}")
