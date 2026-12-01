import os, shutil, time

root = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
build_dir = os.path.join(root, "app", "build")

if os.path.exists(build_dir):
    print(f"Removing {build_dir}...")
    for attempt in range(5):
        try:
            shutil.rmtree(build_dir)
            print("Successfully removed build_dir!")
            break
        except Exception as e:
            print(f"Attempt {attempt+1} failed: {e}")
            time.sleep(1)
else:
    print(f"{build_dir} does not exist.")
