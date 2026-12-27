package cyberpython.client;

import cyberpython.CyberPython;
import cyberpython.SnakeEntity;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendereregistry.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class CyberPythonClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.INSTANCE.register(CyberPython.SNAKE, SnakeRenderer::new);
        EntityRendererRegistry.INSTANCE.register(CyberPython.DRONE, DroneRenderer::new);
        String[] names = {"laser", "mines", "spin"};
        int[] codes = {GLFW.GLFW_KEY_R, GLFW.GLFW_KEY_G, GLFW.GLFW_KEY_V};
        KeyBinding[] keys = new KeyBinding[3];
        for (int i = 0; i < 3; i++) keys[i] = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.cyberpython." + names[i], InputUtil.Type.KEYSYM, codes[i], "category.cyberpython"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            for (int i = 0; i < 3; i++) while (keys[i].wasPressed()) {
                if (client.player != null && client.player.getVehicle() instanceof SnakeEntity) {
                    var buf = PacketByteBufs.create();
                    buf.writeInt(i);
                    ClientPlayNetworking.send(CyberPython.ABILITY, buf);
                }
            }
        });
    }
}
