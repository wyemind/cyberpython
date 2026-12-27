package cyberpython.mixin;

import cyberpython.CyberPython;
import cyberpython.Gear;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** ЛКМ: удар по дуге; у кинжалов руки меняются местами (ЛКМ левая, ПКМ правая). */
@Mixin(ClientPlayerEntity.class)
public class ClientSwingMixin {
    @ModifyVariable(method = "swingHand", at = @At("HEAD"), argsOnly = true)
    private Hand cyberpython$swing(Hand hand) {
        ClientPlayerEntity self = (ClientPlayerEntity) (Object) this;
        boolean daggers = self.getMainHandStack().isOf(Gear.DAGGERS);
        if (hand == Hand.MAIN_HAND && (daggers || self.getMainHandStack().isOf(Gear.AXE)
                || self.getVehicle() instanceof cyberpython.SnakeEntity)
                && MinecraftClient.getInstance().options.attackKey.isPressed()) {
            var buf = PacketByteBufs.create();
            buf.writeInt(12);
            ClientPlayNetworking.send(CyberPython.ABILITY, buf);
        }
        if (!daggers) return hand;
        return hand == Hand.MAIN_HAND ? Hand.OFF_HAND : Hand.MAIN_HAND;
    }
}
