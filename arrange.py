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
    "key.cyberpython.toss": "Кинжалы: бросок", "item.cyberpython.fang": "Клык Кибер-Питона", "item.cyberpython.robo_scythe": "Робо-коса",
    "key.cyberpython.rage": "Змея: ярость", "key.cyberpython.wheel": "Змея: колесо", "key.cyberpython.tower": "Змея: башня",
    "key.cyberpython.drones": "Змея: дроны", "key.cyberpython.serpents": "Коса: змейки", "key.cyberpython.ult": "Коса: казнь",
    "entity.cyberpython.fx": "Эффект", "key.cyberpython.boost": "Крылья: ускорение", "key.cyberpython.dash": "Поножи: рывок",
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


BLACK, EDGE, GREEN, BLUE, YELLOW = (18,18,22,255), (55,58,68,255), (40,230,90,255), (40,130,255,255), (255,210,30,255)
CLEAR = (0,0,0,0)

# ---------- иконки брони 32x32 ----------
def icon(name, shapes):
    grid = {}
    for color, x0, y0, x1, y1 in shapes:
        for x in range(x0, x1):
            for y in range(y0, y1):
                grid[(x, y)] = color
                grid[(31 - x, y)] = color  # симметрия
    def px(x, y):
        if (x, y) not in grid:
            near = any((x+dx, y+dy) in grid for dx, dy in ((1,0),(-1,0),(0,1),(0,-1)))
            return (5,5,8,255) if near else CLEAR
        c = grid[(x, y)]
        if c == EDGE or c == BLACK:
            f = 1.35 - y / 45
            return tuple(min(255, int(v * f)) for v in c[:3]) + (255,)
        return c
    png(A + f"textures/item/{name}.png", 32, 32, px)
    put(A + f"models/item/{name}.json", json.dumps({"parent": "minecraft:item/generated",
        "textures": {"layer0": "cyberpython:item/" + name}}))

icon("cyber_helmet", [(EDGE,4,1,6,5),(EDGE,6,3,8,8),(EDGE,8,6,10,10),(GREEN,4,1,5,3),(BLACK,9,8,16,28),
    (EDGE,11,6,16,10),(GREEN,15,6,16,12),(EDGE,7,13,10,24),(GREEN,10,16,16,18),(GREEN,15,18,16,24),
    ((235,255,240,255),11,16,13,17),(EDGE,12,25,16,29)])
icon("cyber_chestplate", [(EDGE,3,5,10,13),(GREEN,4,7,9,8),(BLACK,9,7,16,27),(EDGE,10,9,16,18),
    (GREEN,14,12,16,16),(GREEN,10,10,12,11),(GREEN,12,11,14,12),(BLACK,4,13,8,24),(EDGE,4,18,8,23),(GREEN,5,20,6,22),
    (EDGE,11,24,16,27)])
icon("cyber_leggings", [(EDGE,8,4,16,9),(GREEN,14,5,16,8),(BLACK,8,9,14,29),(BLACK,14,9,16,13),
    (EDGE,7,15,13,20),(GREEN,9,17,11,18),(GREEN,10,21,11,28)])
icon("cyber_boots", [(BLACK,7,9,13,25),(EDGE,6,9,14,13),(GREEN,6,13,14,14),(BLACK,4,21,13,27),(EDGE,4,23,13,27),
    (GREEN,4,26,13,27),(GREEN,9,16,10,21)])

# ---------- 3D модели оружия ----------
PAL = [BLACK, EDGE, GREEN, (170,255,190,255), BLUE, (170,215,255,255), YELLOW, (255,245,170,255)]
png(A + "textures/item/palette.png", 16, 16, lambda x, y: PAL[x // 2] if y < 8 else PAL[0])

def el(c, x0, y0, x1, y1, z0=7.25, z1=8.75):
    uv = [c * 2, 0, c * 2 + 1, 1]
    return {"from": [x0, y0, z0], "to": [x1, y1, z1],
            "faces": {f: {"uv": uv, "texture": "#p"} for f in ("north","south","east","west","up","down")}}

def model(name, elements, display):
    put(A + f"models/item/{name}.json", json.dumps({"gui_light": "front",
        "textures": {"p": "cyberpython:item/palette", "particle": "cyberpython:item/palette"},
        "elements": elements, "display": display}))

def view(rx, ry, rz, t, s):
    return {"rotation": [rx, ry, rz], "translation": t, "scale": [s, s, s]}

def display(third, first, gui):
    return {"thirdperson_righthand": third, "thirdperson_lefthand": third,
            "firstperson_righthand": first, "firstperson_lefthand": first, "gui": gui,
            "ground": view(0, 0, 0, [0, 3, 0], 0.5), "fixed": view(0, 0, -45, [0, 0, 0], 0.6)}

# большой топор: чёрный, неоновая кромка, зелёная спираль на рукояти
axe = [el(0, 7, -10, 9, 27), el(1, 6.5, -12, 9.5, -10, 6.5, 9.5), el(2, 7.25, -13, 8.75, -12)]
ring = [(6.5,7,8.75,9.5), (8.5,9,8.75,9.5), (8.5,9,6.5,7.25), (6.5,7,6.5,7.25)]
for i in range(24):  # витки вокруг рукояти
    y = -9 + i
    a, b, c, d = [(6.6,8.6,8.9,9.4), (9,9.5,7.4,9.4), (7.4,9.4,6.6,7.1), (6.5,7,6.6,8.6)][i % 4]
    axe.append(el(2, a, y, b, y + 1, c, d))
for x, lo, hi in [(9,18,27),(11,17,28),(13,15,29),(15,12,30),(17,9,31),(19,7,30)]:
    axe += [el(0, x, lo, x + 2, hi), el(2, x, hi, x + 2, hi + 1), el(2, x, lo - 1, x + 2, lo)]
axe += [el(2, 21, 9, 22, 28), el(3, 22, 12, 22.75, 25, 7.6, 8.4), el(1, 9, 20, 17, 24, 6.75, 9.25),
        el(2, 10, 21.5, 19, 22.5, 6.5, 9.5), el(1, 3, 20, 7, 25), el(2, 1, 21.5, 3, 23.5, 7.5, 8.5),
        el(1, 6.5, 19, 9.5, 27, 6.5, 9.5), el(2, 7.25, 27, 8.75, 31)]
model("cyber_axe", axe, display(view(0, 0, 0, [0, 0, 0], 0), view(0, 0, -35, [-2, 5, 0], 0.75),
                                view(0, 0, -45, [-1.5, -1.5, 0], 0.42)))

# кинжалы: узкий изогнутый клинок с цветной режущей кромкой
def dagger(edge, light):
    out = [el(0, 7.25, 0, 8.75, 6), el(1, 7, -1, 9, 0, 7, 9), el(edge, 7.5, -2, 8.5, -1),
           el(edge, 7.1, 2, 8.9, 2.5, 7.1, 8.9), el(edge, 7.1, 4, 8.9, 4.5, 7.1, 8.9),
           el(1, 5.5, 6, 10.5, 7.25, 6.75, 9.25), el(edge, 7.5, 6.25, 8.5, 7, 6.5, 9.5)]
    for y0, y1, x0, x1 in [(7.25,10,7,9.25), (10,13,6.9,9.25), (13,16,6.7,9), (16,18.5,6.5,8.5),
                           (18.5,20.5,6.3,7.9), (20.5,22,6,7.2)]:
        out += [el(0, x0, y0, x1, y1, 7.6, 8.4), el(edge, x1, y0, x1 + 0.5, y1, 7.75, 8.25)]
    out += [el(light, 7.75, 8, 8.25, 16, 7.5, 8.5), el(light, 5.75, 22, 6.75, 23, 7.75, 8.25)]
    return out
hand = display(view(0, -90, 20, [0, 3.5, 1], 0.85), view(0, -90, 50, [1.1, 3.5, 0.5], 0.6),
               view(0, 0, -45, [0, 0, 0], 0.8))
model("cyber_daggers", dagger(6, 7), hand)
model("dagger_left", dagger(4, 5), hand)

# ---------- текстура брони на теле ----------
def shade(c, k):
    return tuple(min(255, int(v * k)) for v in c[:3]) + (255,)

def armor(x, y):
    c = shade(BLACK, 1.0 + ((x * 7 + y * 13) % 5) * 0.08)
    if x % 4 == 0 or y % 6 == 2: c = EDGE            # стыки пластин
    if y % 6 == 3: c = shade(EDGE, 0.7)
    if y < 16:                                        # шлем: полностью закрыт
        if 8 <= x < 16 and (y == 11 or (11 <= x <= 12 and 11 < y < 15)): c = GREEN
        if (x in (3, 20) and 9 < y < 14) or (y < 8 and x in (11, 12)): c = GREEN
    elif 20 <= x < 28:                                # грудь
        if abs(x - 23.5) + 0.5 == 27 - y or (22 <= x <= 25 and 23 <= y <= 24): c = GREEN
    elif x in (5, 6, 45, 46) and y > 21 and y % 3: c = GREEN
    return c
for layer in (1, 2):
    png(f"src/main/resources/assets/minecraft/textures/models/armor/cyber_layer_{layer}.png", 64, 32, armor)

put("src/main/resources/cyberpython.mixins.json", json.dumps({"required": True, "package": "cyberpython.mixin",
    "compatibilityLevel": "JAVA_17", "mixins": ["SwingDurationMixin"], "client": ["BipedPoseMixin", "OffhandDaggerMixin", "PlayerSpinMixin", "ClientSwingMixin", "CineCameraMixin", "HideEntitiesMixin"],
    "injectors": {"defaultRequire": 1}}))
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

# ---------- свои текстуры чешуи и металла ----------
def skin(name, base):
    def px(x, y):
        row = y // 4
        lx, ly = (x + (2 if row % 2 else 0)) % 4, y % 4
        k = [1.3, 1.1, 0.95, 0.6][ly]
        if lx == 0 or (ly == 3 and lx in (1, 3)): k *= 0.65
        return shade(base, k)
    png(A + f"textures/block/{name}.png", 16, 16, px)

def metal(x, y):
    if x % 8 == 0 or y % 8 == 0: return (12, 12, 16, 255)
    if x % 8 in (2, 6) and y % 8 in (2, 6): return (130, 138, 150, 255)
    if y == 12 and 2 <= x < 14: return (40, 200, 220, 255)
    return shade((48, 52, 62), 1.25 - (y % 8) * 0.07)

skin("skin_black", (34, 34, 40))
skin("skin_yellow", (235, 185, 20))
skin("skin_blue", (20, 50, 170))
png(A + "textures/block/skin_metal.png", 16, 16, metal)
for n in ("skin_black", "skin_yellow", "skin_blue", "skin_metal"):
    put(A + f"blockstates/{n}.json", json.dumps({"variants": {"": {"model": "cyberpython:block/" + n}}}))
    put(A + f"models/block/{n}.json", json.dumps({"parent": "minecraft:block/cube_all",
        "textures": {"all": "cyberpython:block/" + n}}))

# ---------- клык и робо-коса ----------
icon("fang", [(BLACK,9,3,16,8),(GREEN,9,7,16,9),((240,238,225,255),10,9,16,14),((225,220,200,255),11,14,16,20),
    ((200,195,175,255),13,20,16,25),(GREEN,14,25,16,29)])
sc = [el(0,7,-12,9,24), el(1,6.5,-13,9.5,-11,6.5,9.5), el(2,6.75,-6,9.25,-1,6.75,9.25), el(1,6.5,-7,9.5,-6,6.5,9.5),
      el(1,6.5,-1,9.5,0,6.5,9.5), el(1,6.75,6,9.25,7,6.75,9.25), el(1,6.5,19,9.5,24,6.5,9.5), el(2,6.25,20,6.75,23,7,9)]
# шестерня
sc += [el(1,5,24,11,31,6.5,9.5), el(1,6,22.5,10,32,6.75,9.25), el(1,3.5,26,12.5,29.5,6.75,9.25), el(2,7,26.5,9,29,6,10)]
# изогнутое лезвие
for x0, x1, lo, hi in [(11,14,24,31), (14,17,22.5,30.5), (17,20,20,29), (20,23,17,26.5), (23,25,13,23),
                       (25,27,9,19), (27,28.5,5,13)]:
    sc += [el(0,x0,lo+2,x1,hi), el(1,x0,hi,x1,hi+1,7,9), el(3,x0,lo,x1,lo+2,7.6,8.4)]
sc += [el(2,12,28,22,29,6.9,9.1)]
model("robo_scythe", sc, display(view(0,0,0,[0,0,0],0), view(0,-90,0,[1.1,5,1],0.7), view(0,0,-45,[-2.5,-2.5,0],0.38)))
recipe("robo_scythe", ["FSS", " # ", "#  "], False)
p = "src/main/resources/data/cyberpython/recipes/robo_scythe.json"
r = json.load(open(p))
r["key"] = {"F": {"item": "cyberpython:fang"}, "S": {"item": "cyberpython:scale"}, "#": {"item": "minecraft:stick"}}
put(p, json.dumps(r))
# жёлтый кинжал в первом лице разворачиваем от игрока
p = A + "models/item/cyber_daggers.json"
d = json.load(open(p))
d["display"]["firstperson_righthand"]["rotation"] = [0, -90, -50]
put(p, json.dumps(d))

# ---------- детали косы и кинжалов ----------
import math
p = A + "models/item/robo_scythe.json"
d = json.load(open(p))
ex = []
for i in range(12):  # зубья шестерни
    a = i * math.pi / 6
    x, y = 8 + math.cos(a) * 5, 27.25 + math.sin(a) * 4.6
    ex.append(el(1, round(x - .6, 2), round(y - .6, 2), round(x + .6, 2), min(32, round(y + .6, 2)), 7, 9))
for i in range(11):  # плетёная рукоять
    ex.append(el(1 if i % 2 else 0, 6.8, 8 + i, 9.2, 8.6 + i, 6.8, 9.2))
for y in (-9, -8, -4, -3):
    ex.append(el(3, 6.6, y, 9.4, y + .4, 6.6, 9.4))
ex += [el(2, 9.5, 19, 10.5, 24, 7.5, 8.5), el(3, 9.7, 20, 10.3, 23, 7.3, 8.7), el(0, 9, 18.5, 11, 19.25, 7, 9),
       el(2, 5.5, 15, 6, 22, 7.75, 8.25), el(2, 5.5, 22, 7, 22.5, 7.75, 8.25)]
for x, y in [(13, 22), (16, 20.5), (19, 18), (22, 15), (24, 11), (26, 7)]:  # зазубрины
    ex.append(el(3, x, y, x + 1, y + 2, 7.7, 8.3))
for x, y in [(14, 27), (18, 25), (22, 21)]:
    ex.append(el(2, x, y, x + 2, y + 1, 6.9, 9.1))
d["elements"] += ex
d["display"]["firstperson_righthand"] = view(0, 120, 0, [1.1, 5, 1], 0.7)
d["display"]["firstperson_lefthand"] = view(0, 120, 0, [1.1, 5, 1], 0.7)
put(p, json.dumps(d))
for name, edge in (("cyber_daggers", 6), ("dagger_left", 4)):
    p = A + f"models/item/{name}.json"
    d = json.load(open(p))
    d["elements"] += [el(edge, 6.75, y, 9.25, y + .3, 7.2, 8.8) for y in (1.5, 3, 5)] + [
        el(edge + 1, 7.6, -.5, 8.4, .5, 6.6, 9.4), el(1, 6, 7.25, 7, 9, 7.6, 8.4), el(edge, 6.25, 13, 6.75, 15, 7.75, 8.25)]
    put(p, json.dumps(d))

# ---------- текстуры декораций казни (32x32, с прозрачностью) ----------
def fx(name, fn):
    png(A + f"textures/block/{name}.png", 32, 32, fn)
    put(A + f"blockstates/{name}.json", json.dumps({"variants": {"": {"model": "cyberpython:block/" + name}}}))
    put(A + f"models/block/{name}.json", json.dumps({"parent": "minecraft:block/cube_all",
        "textures": {"all": "cyberpython:block/" + name}}))

def void(x, y):
    if (x * 37 + y * 91) % 191 == 0: return (120, 255, 160, 255)
    if x % 16 == 0 or y % 16 == 0: return (12, 40, 28, 255)
    return (4, 6 + y // 6, 10 + y // 5, 255)

def rune(x, y):
    d = math.hypot(x - 15.5, y - 15.5)
    a = math.atan2(y - 15.5, x - 15.5)
    if 13.5 < d < 15.5 or 9 < d < 10: return (60, 255, 120, 255)
    if d < 9 and (abs(x - 15.5) < 1 or (abs(y - 10) < 1 and 10 < x < 22) or abs(x - y) < 1 and x < 16
                  or abs(x + y - 31) < 1 and x > 15): return (190, 255, 200, 255)
    if 10 <= d <= 13.5 and int((a + 3.2) * 7) % 3 == 0 and int(d) % 2 == 0: return (40, 200, 90, 255)
    return CLEAR

def flame(core, mid, edge):
    def px(x, y):
        up = 1 - y / 31
        half = 15 * (1 - up) ** 0.7 + 1
        cx = 15.5 + math.sin(y * 0.55) * 4 * up
        d = abs(x - cx) / half
        if d > 1 or (up > 0.55 and (x * 7 + y * 3) % 5 == 0): return CLEAR
        return (core if d < 0.3 else mid if d < 0.65 else edge) + (255,)
    return px

def slash_px(x, y):
    outer = math.hypot(x - 15.5, y - 17)
    inner = math.hypot(x - 15.5, y - 23)
    if outer > 15 or inner < 14: return CLEAR
    return (255, 255, 255, 255) if outer > 12.5 else (90, 255, 140, 255) if outer > 9 else (30, 170, 80, 255)

def boom_px(x, y):
    d = math.hypot(x - 15.5, y - 15.5) + math.sin(math.atan2(y - 15.5, x - 15.5) * 9) * 1.8
    if d > 15: return CLEAR
    if d < 5: return (235, 255, 220, 255)
    if d < 9: return (150, 255, 90, 255)
    return (40, 200, 50, 255) if (x // 3 + y // 3) % 2 == 0 else (20, 120, 40, 255)

fx("fx_void", void)
fx("fx_rune", rune)
fx("fx_red", flame((255, 220, 180), (255, 50, 40), (140, 0, 20)))
fx("fx_green", flame((230, 255, 220), (60, 255, 90), (0, 130, 60)))
fx("fx_slash", slash_px)
fx("fx_boom", boom_px)
