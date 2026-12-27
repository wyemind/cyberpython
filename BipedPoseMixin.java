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
        float swing = (float) Math.sin(e.handSwingProgress * Math.PI);
        rightArm.pitch = -0.9f - swing * 1.1f;
        rightArm.yaw = -0.35f;
        rightArm.roll = 0;
        leftArm.pitch = -1.05f - swing * 0.9f;
        leftArm.yaw = 0.75f;
        leftArm.roll = 0;
    }
}
