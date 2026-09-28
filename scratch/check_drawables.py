import os

drawables_dir = r"c:\Users\w\Desktop\browser app\app\src\main\res\drawable"
needed = ["ic_tab_group_outline", "ic_history", "ic_delete_sweep", "ic_action_plus", "ic_content_copy", "ic_restore_from_trash", "ic_folder", "ic_home"]
for n in needed:
    found = False
    for ext in [".xml", ".png", ".jpg"]:
        if os.path.exists(os.path.join(drawables_dir, n + ext)):
            found = True
            break
    print(f"{n}: {found}")
