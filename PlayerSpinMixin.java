package cyberpython.mixin;

import cyberpython.Gear;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Во время спирали крутится модель игрока, камера не двигается. */
@Mixin(PlayerEntityRenderer.class)
public class PlayerSpinMixin {
    @Inject(method = "setupTransforms(Lnet/minecraft/client/network/AbstractClientPlayerEntity;Lnet/minecraft/client/util/math/MatrixStack;FFF)V",
            at = @At("TAIL"))
    private void cyberpython$spin(AbstractClientPlayerEntity p, MatrixStack m, float progress, float bodyYaw,
                                  float tickDelta, CallbackInfo ci) {
        if (Gear.CLIENT_SPIN.containsKey(p.getId()))
            m.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion((p.age + tickDelta) * 36));
    }
}
