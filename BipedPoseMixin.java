package cyberpython.mixin;

import cyberpython.Gear;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Топор держится двумя руками. */
@Mixin(BipedEntityModel.class)
public class BipedPoseMixin {
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;

    @Inject(method = "setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void cyberpython$twoHands(LivingEntity e, float a, float b, float c, float d, float f, CallbackInfo ci) {
        if (!e.getMainHandStack().isOf(Gear.AXE)) return;
        if (Gear.CLIENT_SPIN.containsKey(e.getId())) { // руки вытянуты вперёд
            rightArm.pitch = -1.55f;
            rightArm.yaw = -0.15f;
            leftArm.pitch = -1.55f;
            leftArm.yaw = 0.45f;
            rightArm.roll = leftArm.roll = 0;
            return;
        }
        float swing = (float) Math.sin(e.handSwingProgress * Math.PI);
        rightArm.pitch = -0.85f - swing * 0.9f;
        rightArm.yaw = -0.75f;
        rightArm.roll = 0;
        leftArm.pitch = -0.65f - swing * 0.9f;
        leftArm.yaw = 0.35f;
        leftArm.roll = 0;
    }
}
