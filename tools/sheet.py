"""Contact sheet of up to N images from a GitHub folder. Usage: sheet.py owner/repo folder out.jpg [N]"""
import io, json, subprocess, sys, urllib.parse, urllib.request
from PIL import Image

repo, folder, out = sys.argv[1], sys.argv[2], sys.argv[3]
n = int(sys.argv[4]) if len(sys.argv) > 4 else 12
tree = json.loads(subprocess.check_output(["gh", "api", "repos/%s/git/trees/HEAD?recursive=1" % repo]))["tree"]
paths = [t["path"] for t in tree if t["type"] == "blob" and t["path"].startswith(folder)
         and t["path"].lower().endswith((".jpg", ".jpeg", ".png", ".webp")) and t.get("size", 0) < 12_000_000]
step = max(1, len(paths) // n)
pick = paths[::step][:n]
print(len(paths), "images;", "names:", [p.split("/")[-1][:28] for p in pick])
tiles = []
for p in pick:
    url = "https://raw.githubusercontent.com/%s/HEAD/%s" % (repo, urllib.parse.quote(p))
    try:
        data = urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "ember-vet"}), timeout=40).read()
        im = Image.open(io.BytesIO(data)).convert("RGB"); im.thumbnail((220, 300)); im.load(); tiles.append(im) if im.size[0] > 1 else None
    except Exception as e:
        print("skip", p, e)
cols = 6; rows = (len(tiles) + cols - 1) // cols
sheet = Image.new("RGB", (cols * 224, rows * 304), "white")
for i, t in enumerate(tiles):
    sheet.paste(t, ((i % cols) * 224, (i // cols) * 304))
sheet.save(out, quality=70)
