package cyberpython.client;

import cyberpython.SnakeEntity;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3f;

/** Временная модель из блоков: позы меняются по состоянию. */
public class SnakeRenderer extends EntityRenderer<SnakeEntity> {
    public SnakeRenderer(EntityRendererFactory.Context ctx) { super(ctx); }

    @Override
    public void render(SnakeEntity e, float yaw, float delta, MatrixStack m, VertexConsumerProvider v, int light) {
        float t = e.age + delta;
        BlockState main = (e.blue() ? Blocks.BLUE_CONCRETE : Blocks.YELLOW_CONCRETE).getDefaultState();
        BlockState dark = Blocks.BLACK_CONCRETE.getDefaultState();
        m.push();
        m.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(-yaw));
        int n = 24;
        for (int i = 0; i < n; i++) {
            float x = 0, y = 0.6f, z = 4 - i * 0.5f, size = i == 0 ? 1.8f : 1.4f - i * 0.03f;
            switch (e.state()) {
                case SnakeEntity.SPIN -> {
                    float a = i * 0.55f + t * 0.6f, r = 0.8f + i * 0.13f;
                    x = (float) Math.cos(a) * r; z = (float) Math.sin(a) * r;
                }
                case SnakeEntity.WHEEL -> {
                    float a = (float) (i * Math.PI * 2 / n) + t * 0.5f;
                    y = 2.8f + (float) Math.sin(a) * 2.4f; z = (float) Math.cos(a) * 2.4f;
                }
                case SnakeEntity.TOWER -> {
                    float a = i * 0.8f;
                    x = (float) Math.cos(a); z = (float) Math.sin(a); y = (n - i) * 0.28f;
                }
                default -> {
                    float wave = e.state() == SnakeEntity.STUN ? 0 : t * 0.2f;
                    x = (float) Math.sin(i * 0.5f - wave) * 0.8f;
                    if (i < 5) y += (5 - i) * 0.45f;   // поднятая голова
                    if (i > 18) y += (i - 18) * 0.55f; // хвост-пушка
                }
            }
            block(m, v, light, i % 4 < 2 ? main : dark, x, y, z, size);
            if (e.state() == SnakeEntity.WHEEL && i % 2 == 0)
                block(m, v, light, Blocks.IRON_BLOCK.getDefaultState(), x + 0.8f, y, z, 0.35f);
            if (i == 0) { // глаза
                block(m, v, 15728880, Blocks.REDSTONE_BLOCK.getDefaultState(), x + 0.6f, y + 0.4f, z + 0.8f, 0.35f);
                block(m, v, 15728880, Blocks.REDSTONE_BLOCK.getDefaultState(), x - 0.6f, y + 0.4f, z + 0.8f, 0.35f);
            }
        }
        m.pop();
        super.render(e, yaw, delta, m, v, light);
    }

    private void block(MatrixStack m, VertexConsumerProvider v, int light, BlockState s,
                       float x, float y, float z, float size) {
        m.push();
        m.translate(x, y, z);
        m.scale(size, size, size);
        m.translate(-0.5, -0.5, -0.5);
        MinecraftClient.getInstance().getBlockRenderManager()
                .renderBlockAsEntity(s, m, v, light, OverlayTexture.DEFAULT_UV);
        m.pop();
    }

    @Override public boolean shouldRender(SnakeEntity e, Frustum f, double x, double y, double z) { return true; }
    @Override public Identifier getTexture(SnakeEntity e) { return PlayerScreenHandler.BLOCK_ATLAS_TEXTURE; }
}
