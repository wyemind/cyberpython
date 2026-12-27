package cyberpython.client;

import cyberpython.FxEntity;
import cyberpython.Skins;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3f;

public class FxRenderer extends EntityRenderer<FxEntity> {
    private static final int GLOW = 15728880;
    public FxRenderer(EntityRendererFactory.Context ctx) { super(ctx); }

    @Override
    public void render(FxEntity e, float yaw, float delta, MatrixStack m, VertexConsumerProvider v, int light) {
        float t = e.age + delta;
        BlockState black = Skins.BLACK.getDefaultState(), yellow = Skins.YELLOW.getDefaultState(),
                metal = Skins.METAL.getDefaultState(), lamp = Blocks.SEA_LANTERN.getDefaultState(),
                green = Blocks.LIME_CONCRETE.getDefaultState(), cyan = Blocks.LIGHT_BLUE_STAINED_GLASS.getDefaultState();
        if (e.stage()) { stage(e, t, delta, m, v); return; }
        m.push();
        if (!e.ufo()) {
            double dx = e.getX() - e.prevX, dz = e.getZ() - e.prevZ;
            if (dx * dx + dz * dz > 0.002) e.face = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90;
            m.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(-e.face));
            Vec3d last = new Vec3d(0, 0.2, 0.5);
            for (int i = 1; i <= 9; i++) {
                Vec3d p = new Vec3d(Math.sin(i * 0.8 - t * 0.6) * 0.22, 0.2, 0.5 - i * 0.18);
                Boxes.link(m, v, light, i % 3 == 0 ? yellow : black, last, p, 0.24f - i * 0.017f, 0.22f - i * 0.016f);
                last = p;
            }
            Boxes.cube(m, v, light, black, new Vec3d(0, 0.22, 0.66), 0.3f, 0.2f, 0.34f);
            for (int s : new int[]{-1, 1})
                Boxes.cube(m, v, GLOW, Blocks.REDSTONE_BLOCK.getDefaultState(), new Vec3d(s * 0.13, 0.28, 0.72), 0.07f, 0.07f, 0.07f);
        } else {
            m.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(t * 4));
            // купол-тарелка слоями
            float[] width = {9f, 8f, 6.5f, 4.5f, 2.5f};
            for (int i = 0; i < 5; i++)
                for (int k = 0; k < 4; k++) {
                    m.push();
                    m.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(k * 22.5f));
                    Boxes.cube(m, v, light, metal, new Vec3d(0, i * 0.45, 0), width[i] * 0.86f, 0.4f + k * 0.01f, width[i] * 0.86f);
                    m.pop();
                }
            for (int i = 0; i < 16; i++) { // зелёные письмена по кругу
                double a = i * Math.PI / 8;
                Boxes.cube(m, v, GLOW, green, new Vec3d(Math.cos(a) * 4.2, 0.3, Math.sin(a) * 4.2),
                        0.3f, i % 3 == 0 ? 0.6f : 0.2f, 0.3f);
            }
            for (int i = 0; i < 6; i++) { // светящиеся шары снизу
                double a = i * Math.PI / 3;
                Vec3d c = new Vec3d(Math.cos(a) * 2.6, -0.8, Math.sin(a) * 2.6);
                Boxes.cube(m, v, GLOW, lamp, c, 1.0f, 1.0f, 1.0f);
                Boxes.cube(m, v, GLOW, cyan, c, 1.6f, 1.6f, 1.6f);
            }
            for (int i = 0; i < 8; i++) { // щупальца
                double a = i * Math.PI / 4;
                Vec3d last = new Vec3d(Math.cos(a) * 1.0, -0.4, Math.sin(a) * 1.0);
                for (int k = 1; k <= 9; k++) {
                    double r = 1.0 + k * 0.22 + Math.sin(t * 0.15 + k * 0.7 + i) * 0.5;
                    Vec3d p = new Vec3d(Math.cos(a) * r, -0.4 - k * 0.55, Math.sin(a) * r);
                    Boxes.link(m, v, light, Blocks.BLUE_CONCRETE.getDefaultState(), last, p, 0.55f - k * 0.045f, 0.55f - k * 0.045f);
                    last = p;
                }
                Boxes.cube(m, v, GLOW, lamp, last, 0.18f, 0.18f, 0.18f);
            }
            // горгулья на макушке
            Boxes.cube(m, v, light, black, new Vec3d(0, 2.8, 0), 0.6f, 1.0f, 0.5f);
            Boxes.cube(m, v, light, black, new Vec3d(0, 3.55, 0.15), 0.45f, 0.45f, 0.5f);
            for (int s : new int[]{-1, 1}) {
                Vec3d a = new Vec3d(s * 0.3, 3.0, 0), b = new Vec3d(s * 1.5, 3.9 + Math.sin(t * 0.2) * 0.3, -0.3);
                Boxes.link(m, v, light, black, a, b, 0.12f, 0.6f);
                Boxes.link(m, v, light, black, b, b.add(s * 0.9, -0.8, 0), 0.08f, 0.45f);
            }
        }
        m.pop();
        super.render(e, yaw, delta, m, v, light);
    }
    /** Декорации казни: всё из моделей со своими текстурами. t совпадает с тиками сцены. */
    private void stage(FxEntity e, float t, float delta, MatrixStack m, VertexConsumerProvider v) {
        BlockState dark = Skins.VOID.getDefaultState(), rune = Skins.RUNE.getDefaultState(),
                red = Skins.RED.getDefaultState(), green = Skins.GREEN.getDefaultState(),
                slash = Skins.SLASH.getDefaultState(), boom = Skins.BOOM.getDefaultState();
        // фон: сплошная сфера с запасом по радиусу, панели заходят друг на друга
        final float radius = 48;
        final int around = 24;
        for (int lat = -30; lat <= 75; lat += 15) for (int i = 0; i < around; i++) {
            float ring = (float) (2 * Math.PI * radius * Math.cos(Math.toRadians(Math.max(0, Math.abs(lat) - 8))) / around);
            float far = radius + (i % 2) * 0.06f + (Math.floorMod(lat / 15, 2)) * 0.12f;
            m.push();
            m.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(i * 360f / around));
            m.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion(-lat));
            Boxes.cube(m, v, GLOW, dark, new Vec3d(0, 0, far), ring * 1.2f, radius * 0.31f, 0.1f);
            if (lat >= 0 && lat <= 45 && (i * 5 + lat / 15) % 7 == 0)
                Boxes.cube(m, v, GLOW, rune, new Vec3d(0, Math.sin(t * 0.05 + i) * 0.8, radius - 1), 4f, 4f, 0.05f);
            m.pop();
        }
        Boxes.cube(m, v, GLOW, dark, new Vec3d(0, radius * 0.98, 0), radius * 0.6f, 0.1f, radius * 0.6f); // крышка
        // круг рун под ногами
        for (int i = 0; i < 16; i++) {
            m.push();
            m.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(t * 2 + i * 22.5f));
            Boxes.cube(m, v, GLOW, rune, new Vec3d(0, 0.06, 5.5), 1.8f, 0.02f, 1.8f);
            m.pop();
        }
        Entity hero = e.world.getEntityById(e.ownerId());
        if (hero != null) {
            Vec3d h = new Vec3d(MathHelper.lerp(delta, hero.lastRenderX, hero.getX()) - MathHelper.lerp(delta, e.lastRenderX, e.getX()),
                    MathHelper.lerp(delta, hero.lastRenderY, hero.getY()) - MathHelper.lerp(delta, e.lastRenderY, e.getY()),
                    MathHelper.lerp(delta, hero.lastRenderZ, hero.getZ()) - MathHelper.lerp(delta, e.lastRenderZ, e.getZ()));
            float power = t < 21 ? 0.6f : t < 93 ? 1f : 0.7f;
            BlockState aura = t < 93 ? red : green;
            for (int i = 0; i < 14; i++) { // аура: языки пламени в два кольца
                double a = i * Math.PI * 2 / 14 + t * 0.12;
                float high = (1.6f + 0.9f * MathHelper.sin(t * 0.8f + i * 2.1f)) * power;
                double r = i % 2 == 0 ? 0.65 : 1.0;
                m.push();
                m.translate(h.x + Math.cos(a) * r, h.y, h.z + Math.sin(a) * r);
                m.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion((float) -Math.toDegrees(a) + 90));
                Boxes.cube(m, v, GLOW, aura, new Vec3d(0, high / 2, 0), 0.6f * power, high, 0.02f);
                m.pop();
            }
            if (t > 93) { // пламя из глаза
                double yaw = Math.toRadians(hero.getYaw());
                Vec3d eye = h.add(-Math.sin(yaw) * 0.34 - Math.cos(yaw) * 0.13, 1.72, Math.cos(yaw) * 0.34 - Math.sin(yaw) * 0.13);
                float flick = 0.3f + 0.08f * MathHelper.sin(t * 2);
                for (int k = 0; k < 2; k++) {
                    m.push();
                    m.translate(eye.x, eye.y, eye.z);
                    m.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(-hero.getYaw() + k * 90));
                    Boxes.cube(m, v, GLOW, green, new Vec3d(0, flick / 2 - 0.04, 0), 0.14f, flick, 0.01f);
                    m.pop();
                }
            }
            if (t < 21) for (int i = 1; i < 10; i++) // шлейф притяжения
                Boxes.cube(m, v, GLOW, green, h.multiply(1 - i / 10.0).add(0, 1, 0), 0.5f, 0.5f, 0.02f);
        }
        if (t >= 30 && t < 76) for (int i = 0; i < 4; i++) { // большие разрезы по врагу
            float age = (t + i * 3) % 12;
            if (age > 7) continue;
            m.push();
            m.translate(0, 1.2, 0);
            m.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion((int) ((t + i * 3) / 12) * 73 + i * 47));
            m.multiply(Vec3f.POSITIVE_Z.getDegreesQuaternion(i * 55 + age * 14));
            float size = 2 + age * 0.5f;
            Boxes.cube(m, v, GLOW, slash, Vec3d.ZERO, size, size, 0.02f);
            m.pop();
        }
        if (t > 148 && t < 172) { // столб света из НЛО
            float w = 0.4f + (t - 148) * 0.07f;
            for (int k = 0; k < 4; k++) {
                m.push();
                m.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(k * 45 + t * 9));
                Boxes.cube(m, v, GLOW, green, new Vec3d(0, 7, 0), w, 14f, 0.02f);
                m.pop();
            }
        }
        if (t >= 170) { // грибовидный взрыв 8 блоков шириной
            float k = Math.min(1, (t - 170) / 9f);
            for (int i = 0; i < 6; i++) {
                m.push();
                m.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(i * 30 + t * 3));
                Boxes.cube(m, v, GLOW, boom, new Vec3d(0, 2.6 * k, 0), 2.2f * k, 5.2f * k, 0.05f);      // ножка
                Boxes.cube(m, v, GLOW, boom, new Vec3d(0, 5.6 * k, 0), 8f * k, 3f * k, 0.05f);          // шляпка
                m.pop();
                m.push();
                m.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(i * 30));
                Boxes.cube(m, v, GLOW, boom, new Vec3d(0, 0.5, 4 * k), 2.4f * k, 1.0f, 0.3f);           // ударная волна
                Boxes.cube(m, v, GLOW, boom, new Vec3d(0, 0.5, -4 * k), 2.4f * k, 1.0f, 0.3f);
                m.pop();
            }
        }
    }

    @Override public boolean shouldRender(FxEntity e, Frustum f, double x, double y, double z) { return true; }
    @Override public Identifier getTexture(FxEntity e) { return PlayerScreenHandler.BLOCK_ATLAS_TEXTURE; }
}
