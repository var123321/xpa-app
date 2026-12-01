import zipfile

apk_path = r"app\build\outputs\apk\slionsFullAgent\debug\ApexBrowser-v2.0.10-slions-full-agent-debug.apk"
with zipfile.ZipFile(apk_path, "r") as z:
    for name in z.namelist():
        if name.endswith(".dex"):
            print("Found dex:", name, z.getinfo(name).file_size)
            data = z.read(name)
            if b"Landroidx/startup/InitializationProvider;" in data:
                print("  InitializationProvider found in", name)
            if b"Landroidx/startup/R$string;" in data:
                print("  androidx/startup/R$string found in", name)
            else:
                print("  androidx/startup/R$string NOT in", name)
