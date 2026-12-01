import os

p = r"app\build\intermediates\merged_res\slionsFullAgentDebug"
if os.path.exists(p):
    print("merged_res exists! Subdirs/files:")
    for root, dirs, files in os.walk(p):
        print(root, len(files))
        for f in files[:5]:
            print("  ", f)
else:
    print(f"{p} DOES NOT EXIST!")
    # Check parent
    parent = r"app\build\intermediates"
    if os.path.exists(parent):
        for item in os.listdir(parent):
            print("  int:", item)
