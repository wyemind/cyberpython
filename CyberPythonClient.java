package cyberpython.client;

import cyberpython.CyberPython;
import cyberpython.SnakeEntity;
import cyberpython.Gear;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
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
    private int spinTicks;

    private static void send(int id) {
        if (MinecraftClient.getInstance().player == null) return;
        var buf = PacketByteBufs.create();
        buf.writeInt(id);
        ClientPlayNetworking.send(CyberPython.ABILITY, buf);
    }

    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.INSTANCE.register(CyberPython.SNAKE, SnakeRenderer::new);
        EntityRendererRegistry.INSTANCE.register(CyberPython.DRONE, DroneRenderer::new);
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof PlayerEntityRenderer player) helper.register(new HornsFeature(player));
        });
        KeyBinding boost = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.cyberpython.boost",
                InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_B, "category.cyberpython"));
        KeyBinding dash = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.cyberpython.dash",
                InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, "category.cyberpython"));
        ClientPlayNetworking.registerGlobalReceiver(Gear.SPIN_VIEW, (client, handler, buf, sender) ->
                client.execute(() -> {
                    spinTicks = 240;
                    client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
                }));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (spinTicks > 0 && --spinTicks == 0) client.options.setPerspective(Perspective.FIRST_PERSON);
            while (boost.wasPressed()) send(10);
            while (dash.wasPressed()) send(11);
        });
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
