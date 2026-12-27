package cyberpython.mixin;

import cyberpython.Gear;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Замах длится дольше, чтобы анимацию было видно. */
@Mixin(LivingEntity.class)
public class SwingDurationMixin {
    @Inject(method = "getHandSwingDuration", at = @At("HEAD"), cancellable = true)
    private void cyberpython$duration(CallbackInfoReturnable<Integer> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.getMainHandStack().isOf(Gear.AXE)) cir.setReturnValue(14);
        else if (self.getMainHandStack().isOf(Gear.DAGGERS)) cir.setReturnValue(8);
    }
}
