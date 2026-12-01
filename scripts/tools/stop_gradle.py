import subprocess, os

root = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
gradlew = os.path.join(root, "gradlew.bat")
print("Stopping gradle daemons...")
res = subprocess.run([gradlew, "--stop"], cwd=root, capture_output=True, text=True)
print(res.stdout)
print(res.stderr)
