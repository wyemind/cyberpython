package cyberpython.client;

import cyberpython.Cine;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.RaycastContext;

/** Плавные планы для всех катсцен. */
public final class CineCamera {
    private static int shot, subjectId, targetId, length, time;
    private static Vec3d pos, look, base, side, origin;

    public static void start(int newShot, int subject, int target, int ticks) {
        shot = newShot; subjectId = subject; targetId = target; length = ticks; time = 0;
        pos = look = base = side = origin = null;
        MinecraftClient.getInstance().options.setPerspective(Perspective.THIRD_PERSON_BACK);
    }

    public static void tick(MinecraftClient c) {
        if (shot == 0) return;
        if (c.world == null || ++time >= length || c.world.getEntityById(subjectId) == null) {
            shot = 0;
            c.options.setPerspective(Perspective.FIRST_PERSON);
        }
    }

    /** Во время казни видны только герой, враг и декорации. */
    public static boolean hides(Entity e) {
        return shot == Cine.ULT && e.getId() != subjectId && e.getId() != targetId
                && !(e instanceof cyberpython.FxEntity);
    }

    public static boolean active() { return shot != 0; }

    private static Vec3d lerped(Entity e, float d) {
        return new Vec3d(MathHelper.lerp(d, e.lastRenderX, e.getX()), MathHelper.lerp(d, e.lastRenderY, e.getY()),
                MathHelper.lerp(d, e.lastRenderZ, e.getZ()));
    }

    /** Возвращает {позиция камеры, точка взгляда} или null. */
    public static Vec3d[] frame(float delta) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (shot == 0 || c.world == null) return null;
        Entity s = c.world.getEntityById(subjectId);
        if (s == null) return null;
        Entity foe = c.world.getEntityById(targetId);
        float t = time + delta;
        Vec3d at = lerped(s, delta), wantPos, wantLook;
        boolean cut = false;
        if (base == null) {
            Vec3d dir = foe != null ? lerped(foe, delta).subtract(at) : Vec3d.fromPolar(0, s.getYaw());
            base = new Vec3d(dir.x, 0.001, dir.z).normalize();
            side = new Vec3d(base.z, 0, -base.x); // влево от героя
            cut = true;
        }
        if (shot == Cine.ULT) {
            Vec3d target = foe != null ? lerped(foe, delta) : at.add(base.multiply(3));
            Vec3d eye = at.add(0, 1.6, 0), facing = Vec3d.fromPolar(0, s.getYaw());
            if (t < 21) { // сбоку следим за притяжением
                wantPos = at.add(side.multiply(6)).add(0, 2, 0);
                wantLook = at.add(0, 1, 0);
            } else if (t < 40 || (t >= 93 && t < 115)) { // крупный план лица
                wantPos = eye.add(facing.multiply(t < 40 ? 1.8 : 1.5 + (t - 93) * 0.01)).add(0, 0.05, 0);
                wantLook = eye;
                cut = time == 21 || time == 93;
            } else if (t < 76) { // облёт вокруг драки
                double a = t * 0.09;
                wantPos = target.add(Math.cos(a) * 5.5, 2.5, Math.sin(a) * 5.5);
                wantLook = target.add(0, 1, 0);
                cut = time == 40;
            } else if (t < 93) {
                wantPos = at.add(side.multiply(9)).add(0, 3.5, 0);
                wantLook = at.add(0, 1, 0);
                cut = time == 76;
            } else { // камера уезжает влево: враг и НЛО
                double k = MathHelper.clamp((t - 115) / 30.0, 0, 1);
                wantPos = at.add(side.multiply(3 + 9 * k)).subtract(base.multiply(3 + 3 * k)).add(0, 2.5 + 2 * k, 0);
                wantLook = target.add(0, 1 + (t < 170 ? 7 * k : 3), 0);
            }
        } else if (shot == Cine.EMERGE) { // неподвижные точки у черепа, взгляд следит за головой
            if (origin == null) origin = at;
            if (t < 55) wantPos = origin.add(14, 7, -2);                  // сбоку: заползает в затылок
            else {
                double k = MathHelper.clamp((t - 55) / 170.0, 0, 1);
                wantPos = origin.add(14 - 24 * k, 6 + 3 * k, 33);         // перед лицом черепа
            }
            cut = cut || time == 55;
            wantLook = at.add(0, 1.5, 0);
        } else { // облёт вокруг змеи
            double a = (shot == Cine.INTRO ? 0.025 : 0.06) * t + Math.atan2(base.z, base.x);
            double r = shot == Cine.INTRO ? 12 - 5 * Math.min(1, t / length) : 10;
            wantPos = at.add(Math.cos(a) * r, shot == Cine.INTRO ? 1.5 + t * 0.03 : 4, Math.sin(a) * r);
            wantLook = at.add(0, 2.2, 0);
        }
        if (shot == Cine.ULT && foe != null) { // камера не уходит далеко от боя и под купол
            Vec3d center = lerped(foe, delta), off = wantPos.subtract(center);
            if (off.length() > 22) wantPos = center.add(off.normalize().multiply(22));
        }
        if (shot != Cine.EMERGE) { // не проваливаемся в стены
            HitResult hit = c.world.raycast(new RaycastContext(wantLook, wantPos, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, s));
            if (hit.getType() != HitResult.Type.MISS)
                wantPos = hit.getPos().add(wantLook.subtract(hit.getPos()).normalize().multiply(0.3));
        }
        if (pos == null || cut) { pos = wantPos; look = wantLook; }
        else {
            pos = pos.add(wantPos.subtract(pos).multiply(0.12));
            look = look.add(wantLook.subtract(look).multiply(0.2));
        }
        return new Vec3d[]{pos, look};
    }
}
