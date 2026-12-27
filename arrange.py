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
    "key.cyberpython.spin": "Змея: спираль", "category.cyberpython": "Cyber Python"}, ensure_ascii=False))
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
