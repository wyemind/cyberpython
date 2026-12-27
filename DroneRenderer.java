package cyberpython.client;

import cyberpython.DroneEntity;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

public class DroneRenderer extends EntityRenderer<DroneEntity> {
    public DroneRenderer(EntityRendererFactory.Context ctx) { super(ctx); }

    @Override
    public void render(DroneEntity e, float yaw, float delta, MatrixStack m, VertexConsumerProvider v, int light) {
        float t = e.age + delta;
        BlockState body = Blocks.BLACK_CONCRETE.getDefaultState(), metal = Blocks.IRON_BLOCK.getDefaultState();
        Boxes.cube(m, v, light, body, new Vec3d(0, 0.3, 0), 0.5f, 0.25f, 0.5f);
        Boxes.cube(m, v, 15728880, Blocks.SEA_LANTERN.getDefaultState(), new Vec3d(0, 0.1, 0), 0.22f, 0.18f, 0.22f);
        Boxes.cube(m, v, light, metal, new Vec3d(0, 0.6, 0), 0.06f, 0.35f, 0.06f); // антенна
        Boxes.cube(m, v, 15728880, Blocks.REDSTONE_BLOCK.getDefaultState(), new Vec3d(0, 0.8, 0), 0.12f, 0.12f, 0.12f);
        for (int i = 0; i < 4; i++) {
            double a = Math.PI / 4 + i * Math.PI / 2;
            Vec3d end = new Vec3d(Math.cos(a) * 0.6, 0.35, Math.sin(a) * 0.6);
            Boxes.link(m, v, light, metal, new Vec3d(0, 0.3, 0), end, 0.08f, 0.08f);
            double b = t * 1.5 + i;
            Vec3d blade = new Vec3d(Math.cos(b) * 0.3, 0, Math.sin(b) * 0.3);
            Vec3d top = end.add(0, 0.1, 0);
            Boxes.link(m, v, light, body, top.subtract(blade), top.add(blade), 0.07f, 0.02f);
        }
        super.render(e, yaw, delta, m, v, light);
    }
    @Override public Identifier getTexture(DroneEntity e) { return PlayerScreenHandler.BLOCK_ATLAS_TEXTURE; }
}
