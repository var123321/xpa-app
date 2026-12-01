import os

p = r"app\build\intermediates\merged_res\slionsFullAgentDebug\mergeSlionsFullAgentDebugResources"
files = os.listdir(p)
print(f"Total flat files: {len(files)}")
for name in ["tv_banner", "styles", "strings", "colors", "ic_launcher"]:
    matches = [f for f in files if name in f]
    print(f"Matches for {name}: {matches[:5]}")
