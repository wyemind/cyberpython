# Раскладывает файлы из корня репозитория по папкам проекта и создаёт ресурсы
import glob, json, os, re, shutil, struct, zlib

def put(path, data):
    os.makedirs(os.path.dirname(path) or ".", exist_ok=True)
    with open(path, "wb") as f:
        f.write(data if isinstance(data, bytes) else data.encode("utf-8"))

for name in glob.glob("*.java"):
    package = re.search(r"package ([\w.]+);", open(name, encoding="utf-8").read()).group(1)
    put(f"src/main/java/{package.replace('.', '/')}/{name}", open(name, "rb").read())
shutil.copy("fabric.mod.json", "src/main/resources/fabric.mod.json") if os.path.isdir("src/main/resources") else put(
    "src/main/resources/fabric.mod.json", open("fabric.mod.json", "rb").read())

A = "src/main/resources/assets/cyberpython/"
put(A + "lang/ru_ru.json", json.dumps({
    "entity.cyberpython.python": "Кибер-Питон", "entity.cyberpython.drone": "Тесла-дрон",
    "item.cyberpython.python_egg": "Яйцо призыва Кибер-Питона", "item.cyberpython.scale": "Чешуя Кибер-Питона",
    "key.cyberpython.laser": "Змея: лазер", "key.cyberpython.mines": "Змея: мины",
    "key.cyberpython.spin": "Змея: спираль",
    "key.cyberpython.boost": "Крылья: ускорение", "key.cyberpython.dash": "Кинжалы: рывок",
    "item.cyberpython.cyber_helmet": "Кибершлем", "item.cyberpython.cyber_chestplate": "Кибернагрудник",
    "item.cyberpython.cyber_leggings": "Киберпоножи", "item.cyberpython.cyber_boots": "Киберботинки",
    "item.cyberpython.cyber_axe": "Двуручный топор Питона", "item.cyberpython.cyber_daggers": "Двойные кинжалы Питона",
    "category.cyberpython": "Cyber Python"}, ensure_ascii=False))
put(A + "models/item/python_egg.json", '{"parent":"minecraft:item/template_spawn_egg"}')
put(A + "models/item/scale.json", '{"parent":"minecraft:item/generated","textures":{"layer0":"cyberpython:item/scale"}}')

def pixel(x, y):
    d = ((x - 7.5) / 5.5) ** 2 + ((y - 8) / 7) ** 2
    if d > 1: return (0, 0, 0, 0)
    if d > 0.7: return (15, 15, 15, 255)
    return (242, 194, 0, 255) if (x // 3 + y // 3) % 2 == 0 else (40, 40, 40, 255)

raw = b"".join(b"\0" + bytes(c for x in range(16) for c in pixel(x, y)) for y in range(16))
def chunk(kind, data):
    return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))
put(A + "textures/item/scale.png", b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 16, 16, 8, 6, 0, 0, 0))
    + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))

import colorsys

def png(path, w, h, fn):
    raw = b"".join(b"\0" + bytes(c for x in range(w) for c in fn(x, y)) for y in range(h))
    put(path, b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
        + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))

# чешуйка: переливающийся градиент жёлтый-зелёный-синий, 16 кадров
def scale_px(x, gy):
    frame, y = gy // 16, gy % 16
    d = ((x - 7.5) / 5.5) ** 2 + ((y - 8) / 7) ** 2
    if d > 1: return (0, 0, 0, 0)
    if d > 0.72: return (10, 20, 20, 255)
    k = abs(((x + y) / 30 + frame / 16) * 2 % 2 - 1)
    light = 1.0 if (x - y) % 5 else 0.75
    return tuple(int(c * 255) for c in colorsys.hsv_to_rgb(0.14 + 0.48 * k, 0.95, light)) + (255,)
png(A + "textures/item/scale.png", 16, 256, scale_px)
put(A + "textures/item/scale.png.mcmeta", '{"animation":{"frametime":2,"interpolate":true}}')

CLEAR, BLACK, EDGE = (0, 0, 0, 0), (18, 18, 22, 255), (45, 45, 55, 255)
GREEN, BLUE, YELLOW = (40, 230, 90, 255), (40, 120, 255, 255), (255, 210, 30, 255)

def icon(name, rows):
    colors = {".": CLEAR, "k": BLACK, "e": EDGE, "g": GREEN, "b": BLUE, "y": YELLOW}
    rows = (rows + ["." * 16] * 16)[:16]
    png(A + f"textures/item/{name}.png", 16, 16, lambda x, y: colors[rows[y].ljust(16, ".")[x]])
    parent = "handheld" if name in ("cyber_axe", "cyber_daggers") else "generated"
    put(A + f"models/item/{name}.json", json.dumps({"parent": "minecraft:item/" + parent,
        "textures": {"layer0": "cyberpython:item/" + name}}))

icon("cyber_helmet", ["", "..e..........e..", "...e........e...", "....ekkkkkke....", "...kkkkkkkkkk...",
    "...kggkkkkggk...", "...kkkkkkkkkk...", "...kkkyykkkkk...", "...kkk.gg.kkk...", "...kk......kk..."])
icon("cyber_chestplate", ["", "..kkk....kkk....", "..kkkk..kkkk....", "..kgkkkkkkgk....", "..kgkkggkkgk....",
    "....kkggkk......", "....kgkkgk......", "....kkkkkk......", "....kggggk......"])
icon("cyber_leggings", ["", "....kkkkkkkk....", "....kggggggk....", "....kkkkkkkk....", "....kkk..kkk....",
    "....kgk..kgk....", "....kgk..kgk....", "....kkk..kkk....", "....kkk..kkk...."])
icon("cyber_boots", ["", "", "", "", "...kk......kk...", "...kgk....kgk...", "...kkk....kkk...",
    "..gkkk....kkkg..", ".kkkkk....kkkkk."])
icon("cyber_axe", ["......kk........", ".....kkkk.......", "....kkkkke......", "...kkkkkkkgk....", "...ekkkkkgkkk...",
    "....ekk.gekkk...", ".......g.kkkk...", "......e...kk....", ".....g..........", "....e...........",
    "...g............", "..e.............", ".g.............."])
icon("cyber_daggers", ["bb............yy", "bbb..........yyy", ".bbk........kyy.", "..bkk......kky..", "...kkk....kkk...",
    "....kkk..kkk....", ".....kk..kk.....", "......e..e......", ".....ege.ege....", "......g...g.....",
    ".....g.....g...."])

def armor(x, y):
    if y % 8 == 3 or (x % 8 == 4 and y % 16 > 10): return GREEN
    return EDGE if x % 4 == 0 else BLACK
for layer in (1, 2):
    png(f"src/main/resources/assets/minecraft/textures/models/armor/cyber_layer_{layer}.png", 64, 32, armor)

def recipe(name, pattern, stick=False):
    key = {"S": {"item": "cyberpython:scale"}}
    if stick: key["#"] = {"item": "minecraft:stick"}
    put(f"src/main/resources/data/cyberpython/recipes/{name}.json", json.dumps({
        "type": "minecraft:crafting_shaped", "pattern": pattern, "key": key,
        "result": {"item": "cyberpython:" + name}}))
recipe("cyber_helmet", ["SSS", "S S"])
recipe("cyber_chestplate", ["S S", "SSS", "SSS"])
recipe("cyber_leggings", ["SSS", "S S", "S S"])
recipe("cyber_boots", ["S S", "S S"])
recipe("cyber_axe", ["SS", "S#", " #"], True)
recipe("cyber_daggers", ["S S", "# #"], True)
