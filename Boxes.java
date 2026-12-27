package cyberpython.client;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3f;

/** Рисует растянутые блоки: из них собраны все модели. */
final class Boxes {
    static void cube(MatrixStack m, VertexConsumerProvider v, int light, BlockState s,
                     Vec3d c, float sx, float sy, float sz) {
        m.push();
        m.translate(c.x, c.y, c.z);
        m.scale(sx, sy, sz);
        m.translate(-0.5, -0.5, -0.5);
        MinecraftClient.getInstance().getBlockRenderManager()
                .renderBlockAsEntity(s, m, v, light, OverlayTexture.DEFAULT_UV);
        m.pop();
    }
    /** Брусок от точки a до точки b. */
    static void link(MatrixStack m, VertexConsumerProvider v, int light, BlockState s,
                     Vec3d a, Vec3d b, float w, float h) {
        Vec3d d = b.subtract(a), mid = a.add(d.multiply(0.5));
        m.push();
        m.translate(mid.x, mid.y, mid.z);
        m.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion((float) Math.toDegrees(Math.atan2(d.x, d.z))));
        m.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion((float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)))));
        cube(m, v, light, s, Vec3d.ZERO, w, h, (float) d.length());
        m.pop();
    }
}
