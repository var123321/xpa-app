import subprocess, os

root = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
gradlew = os.path.join(root, "gradlew.bat")
cmd = [gradlew, ":app:processSlionsFullAgentDebugResources", "--stacktrace", "--info"]
res = subprocess.run(cmd, cwd=root, capture_output=True, text=True, encoding="utf-8", errors="replace")
print("RETURNCODE:", res.returncode)
with open(os.path.join(root, "aapt_info.txt"), "w", encoding="utf-8") as f:
    f.write(res.stdout + "\n--- STDERR ---\n" + res.stderr)
print("Wrote aapt_info.txt, length:", len(res.stdout))
