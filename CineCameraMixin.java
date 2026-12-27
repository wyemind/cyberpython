package cyberpython.mixin;

import cyberpython.client.CineCamera;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CineCameraMixin {
    @Shadow protected abstract void setPos(double x, double y, double z);
    @Shadow protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "update(Lnet/minecraft/world/BlockView;Lnet/minecraft/entity/Entity;ZZF)V", at = @At("TAIL"))
    private void cyberpython$cine(BlockView area, Entity focused, boolean third, boolean inverse, float delta, CallbackInfo ci) {
        Vec3d[] f = CineCamera.frame(delta);
        if (f == null) return;
        Vec3d d = f[1].subtract(f[0]);
        setRotation((float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90,
                (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
        setPos(f[0].x, f[0].y, f[0].z);
    }
}
