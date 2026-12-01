import shutil, os

src = r"scripts\tools\out\581ef4d9.png"
dest = r"C:\Users\w\.gemini\antigravity\brain\c0207b06-cbd4-4053-9bc8-53bbe91a623d\live_device_screen.png"
if os.path.exists(src):
    shutil.copy2(src, dest)
    print("Successfully copied screenshot to artifact directory, size:", os.path.getsize(dest))
else:
    print("Source does not exist:", src)
