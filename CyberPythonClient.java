package cyberpython.client;

import cyberpython.CyberPython;
import cyberpython.SnakeEntity;
import cyberpython.Gear;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.Vec3d;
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
        EntityRendererRegistry.INSTANCE.register(CyberPython.DAGGER, DaggerRenderer::new);
        EntityRendererRegistry.INSTANCE.register(CyberPython.FX, FxRenderer::new);
        String[] extra = {"rage", "wheel", "tower", "drones", "serpents", "ult"};
        int[] extraCodes = {GLFW.GLFW_KEY_J, GLFW.GLFW_KEY_K, GLFW.GLFW_KEY_O, GLFW.GLFW_KEY_N,
                GLFW.GLFW_KEY_Z, GLFW.GLFW_KEY_H};
        int[] extraIds = {3, 4, 5, 6, 20, 21};
        KeyBinding[] more = new KeyBinding[extra.length];
        for (int i = 0; i < extra.length; i++) more[i] = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.cyberpython." + extra[i], InputUtil.Type.KEYSYM, extraCodes[i], "category.cyberpython"));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            for (int i = 0; i < more.length; i++) while (more[i].wasPressed()) send(extraIds[i]);
        });
        ClientPlayNetworking.registerGlobalReceiver(cyberpython.Cine.ID, (client, handler, buf, sender) -> {
            int shot = buf.readInt(), subject = buf.readInt(), target = buf.readInt(), ticks = buf.readInt();
            client.execute(() -> CineCamera.start(shot, subject, target, ticks));
        });
        ClientTickEvents.END_CLIENT_TICK.register(CineCamera::tick);
        net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlocks(
                net.minecraft.client.render.RenderLayer.getCutout(), cyberpython.Skins.RUNE, cyberpython.Skins.RED,
                cyberpython.Skins.GREEN, cyberpython.Skins.SLASH, cyberpython.Skins.BOOM);
        KeyBinding toss = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.cyberpython.toss",
                InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_X, "category.cyberpython"));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toss.wasPressed()) send(14);
        });
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof PlayerEntityRenderer player) helper.register(new HornsFeature(player));
        });
        KeyBinding boost = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.cyberpython.boost",
                InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_B, "category.cyberpython"));
        KeyBinding dash = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.cyberpython.dash",
                InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, "category.cyberpython"));
        ClientPlayNetworking.registerGlobalReceiver(Gear.SPIN_VIEW, (client, handler, buf, sender) -> {
            int id = buf.readInt(), ticks = buf.readInt();
            client.execute(() -> {
                if (ticks > 0) Gear.CLIENT_SPIN.put(id, ticks);
                else Gear.CLIENT_SPIN.remove(id);
                if (client.player != null && client.player.getId() == id)
                    client.options.setPerspective(ticks > 0 ? Perspective.THIRD_PERSON_BACK : Perspective.FIRST_PERSON);
            });
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.world == null) { Gear.CLIENT_SPIN.clear(); return; }
            Gear.CLIENT_SPIN.replaceAll((id, left) -> left - 1);
            Gear.CLIENT_SPIN.values().removeIf(left -> left < -20);
            for (var p : client.world.getPlayers()) { // белые звёзды вместо глаз
                if (p.age % 3 != 0 || p.isInvisible() || !p.getEquippedStack(EquipmentSlot.HEAD).isOf(Gear.HELMET)) continue;
                if (p == client.player && client.options.getPerspective() == Perspective.FIRST_PERSON) continue;
                Vec3d look = p.getRotationVector(), eye = p.getPos().add(0, p.getStandingEyeHeight() + 0.06, 0);
                double r = Math.toRadians(p.getYaw());
                for (int s : new int[]{-1, 1}) {
                    Vec3d q = eye.add(look.multiply(0.36)).add(Math.cos(r) * s * 0.12, 0, Math.sin(r) * s * 0.12);
                    var star = client.particleManager.addParticle(ParticleTypes.END_ROD, q.x, q.y, q.z, 0, 0, 0);
                    if (star != null) { star.scale(0.5f); star.setMaxAge(5); }
                }
            }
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
