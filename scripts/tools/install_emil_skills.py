"""Download skills from emilkowalski/skills GitHub repo into .agents/skills/"""
import os, sys, urllib.request, json

BASE_URL = "https://api.github.com/repos/emilkowalski/skills/contents/skills"
RAW_BASE = "https://raw.githubusercontent.com/emilkowalski/skills/main/skills"
TARGET_DIR = r"c:\Users\w\Desktop\browser app\.agents\skills"

headers = {"User-Agent": "Mozilla/5.0"}

def download_folder(skill_name, relative_path=""):
    folder_url = f"{BASE_URL}/{skill_name}" + (f"/{relative_path}" if relative_path else "")
    req = urllib.request.Request(folder_url, headers=headers)
    try:
        with urllib.request.urlopen(req) as resp:
            items = json.loads(resp.read().decode("utf-8"))
    except Exception as e:
        print(f"Failed to list {folder_url}: {e}")
        return

    for item in items:
        sub_rel = f"{relative_path}/{item['name']}".strip("/")
        if item["type"] == "file":
            dest_file = os.path.join(TARGET_DIR, skill_name, *sub_rel.split("/"))
            os.makedirs(os.path.dirname(dest_file), exist_ok=True)
            print(f"  Downloading {skill_name}/{sub_rel}...")
            file_url = item["download_url"]
            file_req = urllib.request.Request(file_url, headers=headers)
            with urllib.request.urlopen(file_req) as f_resp:
                content = f_resp.read()
            with open(dest_file, "wb") as f_out:
                f_out.write(content)
        elif item["type"] == "dir":
            download_folder(skill_name, sub_rel)

def main():
    req = urllib.request.Request(BASE_URL, headers=headers)
    with urllib.request.urlopen(req) as resp:
        skills = json.loads(resp.read().decode("utf-8"))

    for s in skills:
        if s["type"] == "dir":
            skill_name = s["name"]
            print(f"Installing skill: {skill_name}")
            download_folder(skill_name)

    print("\nAll skills installed successfully!")

if __name__ == "__main__":
    main()
