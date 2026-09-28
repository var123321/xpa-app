import os, re

root = r"c:\Users\w\Desktop\browser app\app\src\main\java"
for r, d, files in os.walk(root):
    for f in files:
        if f.endswith(".kt"):
            path = os.path.join(r, f)
            with open(path, "r", encoding="utf-8", errors="ignore") as file:
                content = file.read()
                if "tab_drawer_view" in content or "TabsDrawerView" in content or "tab_list_item" in content:
                    print(path)
