import os

for root, dirs, files in os.walk(r"app\build\intermediates\merged_manifests"):
    for f in files:
        if f.endswith(".xml"):
            p = os.path.join(root, f)
            with open(p, "r", encoding="utf-8", errors="ignore") as fp:
                c = fp.read()
                if "InitializationProvider" in c or "androidx.startup" in c:
                    print(f"Found in {p}")
                    for line in c.splitlines():
                        if "InitializationProvider" in line or "startup" in line or "provider" in line:
                            print("  ", line.strip())
