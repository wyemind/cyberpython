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
        float p = e.handSwingProgress;
        if (e.getMainHandStack().isOf(Gear.DAGGERS) && p > 0) { // рубящий взмах нужной рукой
            boolean right = e.preferredHand == net.minecraft.util.Hand.MAIN_HAND;
            ModelPart arm = right ? rightArm : leftArm;
            float s = right ? 1 : -1;
            arm.pitch = p < 0.3f ? -2.4f * (p / 0.3f) : -2.4f + 2.2f * (p - 0.3f) / 0.7f;
            arm.yaw = s * (0.5f - 1.3f * p);
            arm.roll = 0;
            return;
        }
        if (!e.getMainHandStack().isOf(Gear.AXE)) return;
        if (Gear.CLIENT_SPIN.containsKey(e.getId())) { // руки вытянуты вперёд
            rightArm.pitch = -1.55f;
            rightArm.yaw = -0.15f;
            leftArm.pitch = -1.55f;
            leftArm.yaw = 0.45f;
            rightArm.roll = leftArm.roll = 0;
            return;
        }
        if (p > 0) { // замах над головой и удар
            rightArm.pitch = leftArm.pitch = Gear.chopArm(p);
            rightArm.yaw = -0.4f;
            leftArm.yaw = 0.4f;
        } else {
            rightArm.pitch = -0.85f;
            rightArm.yaw = -0.75f;
            leftArm.pitch = -0.65f;
            leftArm.yaw = 0.35f;
        }
        rightArm.roll = leftArm.roll = 0;
    }
}
