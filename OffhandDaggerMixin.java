package cyberpython.mixin;

import cyberpython.Gear;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3f;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Вид от первого лица: второй кинжал в пустой левой руке. */
@Mixin(HeldItemRenderer.class)
public class OffhandDaggerMixin {
    @ModifyVariable(method = "renderFirstPersonItem", at = @At("HEAD"), argsOnly = true)
    private ItemStack cyberpython$secondDagger(ItemStack stack) {
        var player = MinecraftClient.getInstance().player;
        if (stack.isEmpty() && player != null && player.getMainHandStack().isOf(Gear.DAGGERS))
            return new ItemStack(Gear.DAGGER_LEFT);
        return stack;
    }

    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
    private void cyberpython$animate(AbstractClientPlayerEntity p, float tickDelta, float pitch, Hand hand, float swing,
                                     ItemStack item, float equip, MatrixStack m, VertexConsumerProvider v, int light,
                                     CallbackInfo ci) {
        m.push();
        if (swing <= 0) return;
        float s = (float) Math.sin(swing * Math.PI);
        if (p.getMainHandStack().isOf(Gear.AXE) && hand == Hand.MAIN_HAND) { // занос назад и рубящий удар
            float angle = swing < 0.4f ? 45 * swing / 0.4f : swing < 0.65f ? 45 - 135 * (swing - 0.4f) / 0.25f
                    : -90 * (1 - swing) / 0.35f;
            m.translate(-0.35 * s, -0.4, -0.7);
            m.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion(angle));
            m.translate(0, 0.4, 0.7);
        } else if (p.getMainHandStack().isOf(Gear.DAGGERS)) { // косой взмах
            int side = hand == Hand.MAIN_HAND ? 1 : -1;
            m.translate(-side * 0.35 * s, 0.15 * s, -0.45 * s);
            m.multiply(Vec3f.POSITIVE_Z.getDegreesQuaternion(side * 35 * s));
        }
    }

    @Inject(method = "renderFirstPersonItem", at = @At("RETURN"))
    private void cyberpython$restore(AbstractClientPlayerEntity p, float tickDelta, float pitch, Hand hand, float swing,
                                     ItemStack item, float equip, MatrixStack m, VertexConsumerProvider v, int light,
                                     CallbackInfo ci) {
        m.pop();
    }
}
