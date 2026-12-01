import os
from PIL import Image, ImageDraw

base_dir = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
src_img_path = os.path.join(r"C:\Users\w\.gemini\antigravity\brain\c0207b06-cbd4-4053-9bc8-53bbe91a623d", "apex_mascot_a2_volt_kitten_wink_1794743033428.jpg")

if not os.path.exists(src_img_path):
    # fallback to res/drawable
    src_img_path = os.path.join(base_dir, "app", "src", "main", "res", "drawable", "apex_mascot_volt_kitten.jpg")

img = Image.open(src_img_path).convert("RGBA")
print("Loaded source image:", img.size)

# Sizes for standard Android mipmaps:
# mdpi: 48, hdpi: 72, xhdpi: 96, xxhdpi: 144, xxxhdpi: 192
densities = {
    "mipmap-mdpi": 48,
    "mipmap-hdpi": 72,
    "mipmap-xhdpi": 96,
    "mipmap-xxhdpi": 144,
    "mipmap-xxxhdpi": 192
}

def make_round_icon(im):
    size = im.size
    mask = Image.new('L', size, 0)
    draw = ImageDraw.Draw(mask)
    draw.ellipse((0, 0, size[0], size[1]), fill=255)
    result = im.copy()
    result.putalpha(mask)
    return result

def make_squircle_icon(im):
    size = im.size
    mask = Image.new('L', size, 0)
    draw = ImageDraw.Draw(mask)
    radius = int(size[0] * 0.22)
    draw.rounded_rectangle((0, 0, size[0], size[1]), radius=radius, fill=255)
    result = im.copy()
    result.putalpha(mask)
    return result

target_dirs = [
    os.path.join(base_dir, "app", "src", "agent", "res"),
    os.path.join(base_dir, "app", "src", "main", "res")
]

for tdir in target_dirs:
    for folder, size in densities.items():
        dst_folder = os.path.join(tdir, folder)
        os.makedirs(dst_folder, exist_ok=True)
        
        # Resample
        resized = img.resize((size, size), Image.Resampling.LANCZOS)
        
        # Standard icon
        squircle = make_squircle_icon(resized)
        squircle.save(os.path.join(dst_folder, "ic_launcher.webp"), "WEBP")
        
        # Round icon
        round_icon = make_round_icon(resized)
        round_icon.save(os.path.join(dst_folder, "ic_launcher_round.webp"), "WEBP")
        
        print(f"Generated {dst_folder} size {size}x{size}")

# Also generate 512x512 playstore icon
playstore_512 = img.resize((512, 512), Image.Resampling.LANCZOS)
playstore_512.save(os.path.join(base_dir, "app", "src", "agent", "ic_launcher-playstore.png"), "PNG")
playstore_512.save(os.path.join(base_dir, "app", "src", "main", "ic_launcher-playstore.png"), "PNG")
print("Saved 512x512 playstore icons")

# For adaptive icon foreground (108dp canvas, safe zone 72dp -> 66.6% center)
# Create a 432x432 foreground with character centered in 288x288 safe zone
fg_canvas = Image.new("RGBA", (432, 432), (0, 0, 0, 0))
char_size = 320
char_resized = img.resize((char_size, char_size), Image.Resampling.LANCZOS)
char_squircle = make_squircle_icon(char_resized)
offset = ((432 - char_size) // 2, (432 - char_size) // 2)
fg_canvas.paste(char_squircle, offset, char_squircle)

for tdir in [os.path.join(base_dir, "app", "src", "agent", "res", "drawable"),
             os.path.join(base_dir, "app", "src", "main", "res", "drawable")]:
    os.makedirs(tdir, exist_ok=True)
    fg_canvas.save(os.path.join(tdir, "ic_launcher_volt_foreground.png"), "PNG")
    print("Saved adaptive foreground to", tdir)
