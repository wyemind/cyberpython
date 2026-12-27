package cyberpython.client;

import cyberpython.DaggerEntity;
import cyberpython.Gear;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.model.json.ModelTransformation;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3f;

public class DaggerRenderer extends EntityRenderer<DaggerEntity> {
    public DaggerRenderer(EntityRendererFactory.Context ctx) { super(ctx); }

    @Override
    public void render(DaggerEntity e, float yaw, float delta, MatrixStack m, VertexConsumerProvider v, int light) {
        m.push();
        m.translate(0, 0.3, 0);
        m.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion((e.age + delta) * 55)); // крутится плашмя
        m.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion(90));
        MinecraftClient.getInstance().getItemRenderer().renderItem(e,
                new ItemStack(e.left() ? Gear.DAGGER_LEFT : Gear.DAGGERS), ModelTransformation.Mode.NONE,
                false, m, v, e.world, 15728880, OverlayTexture.DEFAULT_UV, e.getId());
        m.pop();
        super.render(e, yaw, delta, m, v, light);
    }
    @Override public Identifier getTexture(DaggerEntity e) { return PlayerScreenHandler.BLOCK_ATLAS_TEXTURE; }
}
