package cyberpython.client;

import cyberpython.Gear;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.util.math.Vec3d;

/** Рога назад и светящиеся глаза на киберс шлеме. */
public class HornsFeature extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
    public HornsFeature(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> c) {
        super(c);
    }

    @Override
    public void render(MatrixStack m, VertexConsumerProvider v, int light, AbstractClientPlayerEntity p, float limbAngle,
                       float limbDistance, float tickDelta, float progress, float headYaw, float headPitch) {
        if (p.isInvisible() || !p.getEquippedStack(EquipmentSlot.HEAD).isOf(Gear.HELMET)) return;
        BlockState black = Blocks.NETHERITE_BLOCK.getDefaultState(), green = Blocks.LIME_CONCRETE.getDefaultState();
        m.push();
        getContextModel().head.rotate(m);
        for (int s : new int[]{-1, 1}) { // в модели игрока вверх это -Y, назад +Z
            Vec3d a = new Vec3d(s * 0.2, -0.48, -0.05), b = new Vec3d(s * 0.3, -0.72, 0.2), c = new Vec3d(s * 0.34, -0.74, 0.55);
            Boxes.link(m, v, light, black, a, b, 0.13f, 0.13f);
            Boxes.link(m, v, light, black, b, c, 0.09f, 0.09f);
            Boxes.link(m, v, 15728880, green, c, c.add(s * 0.01, 0.03, 0.18), 0.05f, 0.05f);
            Boxes.cube(m, v, 15728880, Blocks.SEA_LANTERN.getDefaultState(),
                    new Vec3d(s * 0.13, -0.26, -0.33), 0.13f, 0.06f, 0.03f);
        }
        m.pop();
    }
}
