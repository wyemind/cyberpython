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
    @Override public boolean shouldRender(FxEntity e, Frustum f, double x, double y, double z) { return true; }
    @Override public Identifier getTexture(FxEntity e) { return PlayerScreenHandler.BLOCK_ATLAS_TEXTURE; }
}
