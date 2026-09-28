import os

drawables_dir = r"c:\Users\w\Desktop\browser app\app\src\main\res\drawable"
files = [f for f in os.listdir(drawables_dir) if f.startswith("ic_")]
print("Found", len(files), "ic_ icons. Sample:")
for f in sorted(files)[:30]:
    print(f)
