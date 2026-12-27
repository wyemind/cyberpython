package cyberpython.client;

import cyberpython.SnakeEntity;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3f;

public class SnakeRenderer extends EntityRenderer<SnakeEntity> {
    private static final int N = 36, GLOW = 15728880;
    private static final BlockState BLACK = cyberpython.Skins.BLACK.getDefaultState(),
            YELLOW = cyberpython.Skins.YELLOW.getDefaultState(), BLUE = cyberpython.Skins.BLUE.getDefaultState(),
            IRON = Blocks.IRON_BLOCK.getDefaultState(), DARK = cyberpython.Skins.METAL.getDefaultState(),
            COPPER = Blocks.COPPER_BLOCK.getDefaultState(), LAMP = Blocks.SEA_LANTERN.getDefaultState(),
            RED = Blocks.REDSTONE_BLOCK.getDefaultState(), FANG = Blocks.QUARTZ_BLOCK.getDefaultState(),
            SPIKE = Blocks.POINTED_DRIPSTONE.getDefaultState(),
            GLASS = Blocks.LIGHT_BLUE_STAINED_GLASS.getDefaultState();

    public SnakeRenderer(EntityRendererFactory.Context ctx) { super(ctx); }

    @Override
    public void render(SnakeEntity e, float yaw, float delta, MatrixStack m, VertexConsumerProvider v, int light) {
        float t = e.age + delta;
        int state = e.visual();
        m.push();
        m.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(-yaw));
        Vec3d[] pts = new Vec3d[N];
        float since = t - e.stateStart;
        float blend = MathHelper.clamp(since / 25f, 0, 1);
        for (int i = 0; i < N; i++) {
            Vec3d from = point(e.prevState, i, t);
            pts[i] = from.add(point(state, i, t).subtract(from).multiply(blend));
        }
        float broken = e.deathTime == 0 ? 0 : e.deathTime + delta;

        if (state == SnakeEntity.EMERGE) {
            Vec3d now = e.getPos();
            java.util.Iterator<Vec3d> it = e.trail.iterator();
            Vec3d last = now, cur = now;
            double walked = 0;
            float turn = (float) Math.toRadians(yaw);
            for (int i = 0; i < N; i++) {
                double need = i * 0.42;
                while (walked < need && it.hasNext()) {
                    Vec3d older = it.next();
                    walked += older.distanceTo(cur);
                    last = cur;
                    cur = older;
                }
                pts[i] = cur.subtract(now).rotateY(turn).add(0, 0.8, 0);
            }
        }
        float progress = MathHelper.clamp((t - e.stateStart) / 100f, 0, 1);
        for (int i = 0; i < N - 1; i++) {
            float w = i < 24 ? 1.15f : 1.15f - (i - 24) * 0.07f;
            float gone = broken - (N - 1 - i) * 4; // сколько тиков часть уже отвалилась
            if (broken > 0 && gone > 20) continue;
            m.push();
            if (broken > 0 && gone > 0) m.translate((i % 2 == 0 ? 1 : -1) * gone * 0.06, -gone * gone * 0.006, 0);
            Boxes.link(m, v, light, BLACK, pts[i], pts[i + 1], w, w * 0.85f);
            BlockState spot = color(e, i, progress, t);
            int glow = state == SnakeEntity.SHIFT || state == SnakeEntity.STUN && (int) t % 6 < 3 ? GLOW : light;
            Vec3d d = pts[i + 1].subtract(pts[i]);
            // неровные пятна: то на спине, то по бокам
            if (i % 3 == 0) Boxes.link(m, v, glow, spot, pts[i].add(0, 0.08, 0), pts[i].add(d.multiply(0.9)).add(0, 0.08, 0),
                    w * 0.55f, w * 0.85f);
            if (i % 3 == 1) Boxes.link(m, v, glow, spot, pts[i].add(0, -0.05, 0), pts[i].add(d.multiply(0.6)).add(0, -0.05, 0),
                    w * 1.06f, w * 0.4f);
            if (i % 5 == 2) Boxes.link(m, v, glow, spot, pts[i].add(d.multiply(0.3)).add(0, 0.2, 0), pts[i + 1].add(0, 0.2, 0),
                    w * 0.9f, w * 0.5f);
            Boxes.link(m, v, light, DARK, pts[i].add(0, -w * 0.4, 0), pts[i + 1].add(0, -w * 0.4, 0), w * 0.7f, 0.16f);
            if (i % 2 == 0 && i > 2) { // шипы вдоль хребта
                Vec3d base = pts[i].add(0, w * 0.4, 0), tip = base.add(d.multiply(0.7)).add(0, w * 0.55, 0);
                Boxes.link(m, v, light, DARK, base, tip, 0.14f, 0.24f);
                Boxes.cube(m, v, GLOW, spot, tip, 0.11f, 0.11f, 0.11f);
            }
            if (i % 6 == 4) // светящиеся кибер-суставы
                Boxes.link(m, v, GLOW, spot, pts[i], pts[i].add(d.multiply(0.22)), w * 1.14f, w * 0.98f);
            if (i == N - 2) { // пушка на хвосте
                Vec3d tip = pts[N - 1];
                Boxes.cube(m, v, light, DARK, tip, 0.8f, 0.8f, 0.8f);
                Boxes.cube(m, v, GLOW, LAMP, tip.add(0, 0.45, 0), 0.35f, 0.35f, 0.35f);
                for (int side : new int[]{-1, 1})
                    Boxes.link(m, v, light, IRON, tip.add(side * 0.4, 0, 0), tip.add(side * 0.6, 0.7, 0.3), 0.14f, 0.14f);
            }
            m.pop();
        }

        Vec3d forward = state == SnakeEntity.WHEEL || state == SnakeEntity.EMERGE && pts[0].distanceTo(pts[1]) > 0.05 ? pts[0].subtract(pts[1]) : new Vec3d(0, 0, 1);
        if (broken < N * 4) head(e, m, v, light, pts[0], forward, progress, t);

        if (state == SnakeEntity.WHEEL) for (int i = 1; i < N; i += 2) {
            for (int side : new int[]{-1, 1}) spike(m, v, light, pts[i].add(side * 1.0, 0, 0), 0, -side * 90);
            float a = (float) Math.toDegrees(Math.atan2(pts[i].z, pts[i].y - 3));
            Vec3d out = pts[i].subtract(0, 3, 0).normalize();
            spike(m, v, light, pts[i].add(out), a, 0);
        }
        if (state == SnakeEntity.TOWER) { // части башни падают с неба
            float fall = 1 - MathHelper.clamp(since / 30f, 0, 1);
            m.push();
            m.translate(0, fall * fall * 14, 0);
            tower(e, m, v, light, t);
            m.pop();
        }
        m.pop();

        BlockPos end = e.beamEnd();
        if (!end.equals(BlockPos.ORIGIN)) { // лазер: ядро, оболочка и кольца
            Vec3d pos = new Vec3d(MathHelper.lerp(delta, e.lastRenderX, e.getX()),
                    MathHelper.lerp(delta, e.lastRenderY, e.getY()), MathHelper.lerp(delta, e.lastRenderZ, e.getZ()));
            double r = Math.toRadians(e.bodyYaw);
            Vec3d from = new Vec3d(Math.sin(r) * 6, 3.5, -Math.cos(r) * 6);
            Vec3d to = Vec3d.ofCenter(end).subtract(pos), d = to.subtract(from);
            float pulse = 1 + 0.25f * MathHelper.sin(t * 1.8f);
            Boxes.link(m, v, GLOW, LAMP, from, to, 0.3f * pulse, 0.3f * pulse);
            Boxes.link(m, v, GLOW, GLASS, from, to, 0.7f * pulse, 0.7f * pulse);
            for (int i = 0; i < 8; i++) {
                double k = (i + t * 0.25) % 8 / 8;
                Vec3d c = from.add(d.multiply(k));
                Boxes.link(m, v, GLOW, GLASS, c, c.add(d.normalize().multiply(0.2)), 1.3f, 1.3f);
            }
            Boxes.cube(m, v, GLOW, LAMP, from, pulse, pulse, pulse);
        }
        super.render(e, yaw, delta, m, v, light);
    }

    private Vec3d point(int state, int i, float t) {
        switch (state) {
            case SnakeEntity.SPIN -> {
                double a = i * 0.45 + t * 0.6, r = 0.8 + i * 0.1;
                return new Vec3d(Math.cos(a) * r, 0.7, Math.sin(a) * r);
            }
            case SnakeEntity.WHEEL -> {
                double a = i * Math.PI * 2 / N + t * 0.5;
                return new Vec3d(0, 3 + Math.sin(a) * 2.5, Math.cos(a) * 2.5);
            }
            case SnakeEntity.TOWER -> {
                double a = i * 0.6, r = 1.0 + i * 0.02;
                return new Vec3d(Math.cos(a) * r, 0.5 + (N - 1 - i) * 0.15, Math.sin(a) * r);
            }
            default -> {
                double wave = state == SnakeEntity.STUN ? 0 : t * 0.2;
                double x = Math.sin(i * 0.33 - wave) * 0.9 * Math.min(1, i / 8.0), y = 0.6, z = 4 - i * 0.34;
                if (i < 9) y += (9 - i) * 0.24;
                if (i > 27) y += (i - 27) * 0.36;
                return new Vec3d(x, y, z);
            }
        }
    }

    private BlockState color(SnakeEntity e, int i, float progress, float t) {
        if (e.state() == SnakeEntity.SHIFT) { // перелив из жёлтого в синий волной от головы
            double edge = progress * (N + 8) - 4;
            if (i < edge - 3) return BLUE;
            if (i < edge + 3) return ((int) (t / 2) + i) % 2 == 0 ? BLUE : YELLOW;
            return YELLOW;
        }
        return e.blue() ? BLUE : YELLOW;
    }

    private void head(SnakeEntity e, MatrixStack m, VertexConsumerProvider v, int light,
                      Vec3d at, Vec3d forward, float progress, float t) {
        BlockState spot = color(e, 0, progress, t);
        m.push();
        m.translate(at.x, at.y, at.z);
        m.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion((float) Math.toDegrees(Math.atan2(forward.x, forward.z))));
        m.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(MathHelper.sin(t * 0.07f) * 10)); // голова покачивается
        m.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion(MathHelper.sin(t * 0.11f) * 6));
        Boxes.cube(m, v, light, BLACK, new Vec3d(0, 0, 0.3), 1.5f, 0.8f, 1.1f);      // череп
        Boxes.cube(m, v, light, BLACK, new Vec3d(0, -0.05, 1.3), 1.05f, 0.6f, 1.0f); // морда
        Boxes.cube(m, v, light, BLACK, new Vec3d(0, -0.1, 2.0), 0.65f, 0.45f, 0.5f); // нос
        Boxes.cube(m, v, light, spot, new Vec3d(0, 0.38, 0.9), 0.3f, 0.12f, 2.2f);   // полоса
        float open = e.state() == SnakeEntity.BITE ? 0.55f : 0.08f + 0.04f * MathHelper.sin(t * 0.1f);
        Boxes.link(m, v, light, spot, new Vec3d(0, -0.45, 0.1), new Vec3d(0, -0.5 - open, 2.0), 0.8f, 0.22f); // челюсть
        for (int side : new int[]{-1, 1}) {
            Boxes.cube(m, v, GLOW, RED, new Vec3d(side * 0.66, 0.2, 0.75), 0.22f, 0.16f, 0.36f); // глаза
            Boxes.cube(m, v, light, spot, new Vec3d(side * 0.62, 0.38, 0.65), 0.3f, 0.14f, 0.8f); // брови
            Boxes.cube(m, v, light, spot, new Vec3d(side * 0.54, -0.2, 1.3), 0.08f, 0.14f, 1.3f);
            // изогнутые клыки: большой, малый и нижний
            Vec3d f0 = new Vec3d(side * 0.3, -0.3, 1.95), f1 = new Vec3d(side * 0.34, -0.72, 2.12),
                    f2 = new Vec3d(side * 0.3, -1.08, 1.98);
            Boxes.link(m, v, light, FANG, f0, f1, 0.16f, 0.16f);
            Boxes.link(m, v, light, FANG, f1, f2, 0.09f, 0.09f);
            Boxes.cube(m, v, GLOW, Blocks.SLIME_BLOCK.getDefaultState(), f2, 0.08f, 0.1f, 0.08f); // яд
            Boxes.link(m, v, light, FANG, new Vec3d(side * 0.4, -0.3, 1.4), new Vec3d(side * 0.42, -0.65, 1.35), 0.09f, 0.09f);
            Boxes.link(m, v, light, FANG, new Vec3d(side * 0.3, -0.5 - open * 0.8, 1.7),
                    new Vec3d(side * 0.3, -0.2 - open * 0.8, 1.75), 0.08f, 0.08f);
            // щёки-пластины, рога-антенны, ноздри
            Boxes.link(m, v, light, DARK, new Vec3d(side * 0.75, -0.05, 0.7), new Vec3d(side * 1.15, 0.1, -0.5), 0.14f, 0.7f);
            Boxes.link(m, v, GLOW, spot, new Vec3d(side * 0.86, 0.05, 0.5), new Vec3d(side * 1.17, 0.15, -0.4), 0.06f, 0.1f);
            Boxes.link(m, v, light, DARK, new Vec3d(side * 0.45, 0.4, 0.2), new Vec3d(side * 0.75, 1.05, -0.7), 0.18f, 0.18f);
            Boxes.link(m, v, GLOW, spot, new Vec3d(side * 0.75, 1.05, -0.7), new Vec3d(side * 0.8, 1.15, -1.1), 0.09f, 0.09f);
            Boxes.cube(m, v, GLOW, RED, new Vec3d(side * 0.18, 0.04, 2.28), 0.09f, 0.07f, 0.04f);
        }
        Boxes.cube(m, v, light, Blocks.RED_CONCRETE.getDefaultState(), new Vec3d(0, -0.38, 1.0), 0.6f, 0.08f, 1.6f); // пасть
        Boxes.cube(m, v, light, DARK, new Vec3d(0, 0.45, 0.15), 0.9f, 0.16f, 0.8f); // лобовая броня
        if ((int) t % 40 < 12) { // раздвоенный язык
            Vec3d base = new Vec3d(0, -0.4, 2.2), fork = new Vec3d(0, -0.45, 2.9);
            Boxes.link(m, v, light, RED, base, fork, 0.1f, 0.05f);
            for (int side : new int[]{-1, 1})
                Boxes.link(m, v, light, RED, fork, fork.add(side * 0.2, 0, 0.35), 0.07f, 0.04f);
        }
        m.pop();
    }

    private void spike(MatrixStack m, VertexConsumerProvider v, int light, Vec3d at, float rotX, float rotZ) {
        m.push();
        m.translate(at.x, at.y, at.z);
        m.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion(rotX));
        m.multiply(Vec3f.POSITIVE_Z.getDegreesQuaternion(rotZ));
        Boxes.cube(m, v, light, SPIKE, Vec3d.ZERO, 1.2f, 1.2f, 1.2f);
        m.pop();
    }

    private void tower(SnakeEntity e, MatrixStack m, VertexConsumerProvider v, int light, float t) {
        Boxes.cube(m, v, light, DARK, new Vec3d(0, 0.15, 0), 4.2f, 0.3f, 4.2f);
        for (int x : new int[]{-1, 1}) for (int z : new int[]{-1, 1}) { // опоры
            Boxes.link(m, v, light, IRON, new Vec3d(x * 2.2, 0, z * 2.2), new Vec3d(x * 0.9, 5.5, z * 0.9), 0.3f, 0.3f);
            Boxes.cube(m, v, GLOW, LAMP, new Vec3d(x * 1.9, 0.5, z * 1.9), 0.4f, 0.4f, 0.4f);
        }
        for (int i = 0; i < 4; i++) { // четыре пушки
            m.push();
            m.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(i * 90));
            Boxes.cube(m, v, light, DARK, new Vec3d(0, 3, 1.5), 0.8f, 0.7f, 0.8f);
            Boxes.cube(m, v, light, IRON, new Vec3d(0, 3, 2.3), 0.4f, 0.4f, 1.0f);
            Boxes.cube(m, v, GLOW, Blocks.MAGMA_BLOCK.getDefaultState(), new Vec3d(0, 3, 2.85), 0.3f, 0.3f, 0.15f);
            m.pop();
        }
        Boxes.cube(m, v, light, DARK, new Vec3d(0, 5.6, 0), 2.2f, 0.25f, 2.2f);
        Boxes.cube(m, v, light, IRON, new Vec3d(0, 6.6, 0), 0.3f, 2.0f, 0.3f); // катушка теслы
        for (int i = 0; i < 4; i++) {
            float w = 1.5f - i * 0.25f;
            Boxes.cube(m, v, light, COPPER, new Vec3d(0, 6.0 + i * 0.4, 0), w, 0.15f, w);
        }
        Boxes.cube(m, v, GLOW, LAMP, new Vec3d(0, 7.9, 0), 0.8f, 0.8f, 0.8f);
        for (int i = 0; i < 6; i++) {
            double a = t * 0.2 + i * Math.PI / 3;
            Boxes.cube(m, v, GLOW, GLASS, new Vec3d(Math.cos(a) * 1.2, 7.9 + Math.sin(a * 2) * 0.3, Math.sin(a) * 1.2),
                    0.25f, 0.25f, 0.25f);
        }
    }

    @Override public boolean shouldRender(SnakeEntity e, Frustum f, double x, double y, double z) { return true; }
    @Override public Identifier getTexture(SnakeEntity e) { return PlayerScreenHandler.BLOCK_ATLAS_TEXTURE; }
}
