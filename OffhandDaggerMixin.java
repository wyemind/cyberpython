package cyberpython.mixin;

import cyberpython.Gear;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.item.ItemStack;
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
}
