package cyberpython;

import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.SwordItem;
import net.minecraft.item.ToolMaterials;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.LiteralText;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3f;
import net.minecraft.util.registry.Registry;

/** Клык, робо-коса, мини-змейки и катсцена с НЛО. */
public final class Reaper {
    public static final Identifier VIEW = new Identifier("cyberpython", "view");
    public static final Item FANG = new Item(new Item.Settings().group(ItemGroup.MISC).fireproof());
    public static final Item SCYTHE = new SwordItem(ToolMaterials.NETHERITE, 35, -3.0f,
            new Item.Settings().group(ItemGroup.COMBAT).fireproof());

    private static class Scene { LivingEntity target; Vec3d start, near, back; float yaw; int t; }
    private static final Map<UUID, Scene> SCENES = new HashMap<>();
    private static final Map<UUID, Integer> SNAKES_READY = new HashMap<>(), ULT_READY = new HashMap<>();

    public static void register() {
        Registry.register(Registry.ITEM, new Identifier("cyberpython", "fang"), FANG);
        Registry.register(Registry.ITEM, new Identifier("cyberpython", "robo_scythe"), SCYTHE);
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) tick(p);
        });
    }

    /** Кто под прицелом (до 32 блоков). */
    private static LivingEntity aimed(ServerPlayerEntity p) {
        Vec3d eye = p.getEyePos(), look = p.getRotationVector();
        LivingEntity best = null;
        double score = 0.96;
        for (LivingEntity e : Gear.targets(p, p.getBoundingBox().expand(32))) {
            Vec3d d = e.getBoundingBox().getCenter().subtract(eye);
            double dot = d.normalize().dotProduct(look);
            if (dot > score && p.canSee(e)) { score = dot; best = e; }
        }
        return best;
    }

    private static boolean ready(Map<UUID, Integer> map, ServerPlayerEntity p, int cooldown) {
        int now = p.getServer().getTicks(), at = map.getOrDefault(p.getUuid(), 0);
        if (now < at) {
            p.sendMessage(new LiteralText("Перезарядка: " + (at - now) / 20 + " с"), true);
            return false;
        }
        map.put(p.getUuid(), now + cooldown);
        return true;
    }

    /** id 20: мини-змейки, id 21: катсцена */
    public static void key(ServerPlayerEntity p, int id) {
        if (!p.getMainHandStack().isOf(SCYTHE) || SCENES.containsKey(p.getUuid())) return;
        LivingEntity target = aimed(p);
        if (target == null) {
            p.sendMessage(new LiteralText("Наведи прицел на врага").formatted(Formatting.RED), true);
            return;
        }
        if (id == 20 && ready(SNAKES_READY, p, 300)) {
            for (int i = 0; i < 4; i++) {
                FxEntity s = CyberPython.FX.create(p.world);
                s.start(p, target, p.getPos().add((i - 1.5) * 0.9, 0.3 + (i % 2) * 0.8, 0), false);
                p.world.spawnEntity(s);
            }
            sound(p, SoundEvents.ENTITY_EVOKER_PREPARE_SUMMON, 1.4f);
        }
        if (id == 21 && ready(ULT_READY, p, 1200)) {
            Scene s = new Scene();
            s.target = target;
            s.start = p.getPos();
            Vec3d d = target.getPos().subtract(s.start);
            Vec3d dir = new Vec3d(d.x, 0, d.z).normalize();
            s.near = target.getPos().subtract(dir.multiply(1.8 + target.getWidth() / 2));
            s.yaw = (float) Math.toDegrees(Math.atan2(dir.z, dir.x)) - 90;
            SCENES.put(p.getUuid(), s);
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 200, 4, false, false));
            view(p, 1);
        }
    }

    private static void tick(ServerPlayerEntity p) {
        Scene s = SCENES.get(p.getUuid());
        if (s == null) return;
        ServerWorld w = p.getWorld();
        int t = ++s.t;
        if (!p.isAlive() || s.target.world != w || t > 190) { end(p); return; }
        Vec3d foe = s.target.getPos();
        if (t <= 20) { // притягивается к врагу
            Vec3d at = s.start.add(s.near.subtract(s.start).multiply(t / 20.0));
            move(p, at, s.yaw);
            for (double k = 0; k < 1; k += 0.1)
                dust(w, at.add(foe.subtract(at).multiply(k)).add(0, 1, 0), 0.2f, 1f, 0.3f);
        } else if (t <= 75) { // ярость: камера на лицо
            move(p, s.near, s.yaw);
            if (t == 21) { view(p, 2); sound(p, SoundEvents.ENTITY_RAVAGER_ROAR, 1.2f); }
            for (int i = 0; i < 4; i++) {
                double a = t * 0.5 + i * Math.PI / 2;
                dust(w, s.near.add(Math.cos(a) * 0.8, (t + i * 7) % 20 / 10.0, Math.sin(a) * 0.8), 1f, 0.05f, 0.05f);
            }
            if (t == 40) view(p, 1);
            if (t >= 30 && t % 4 == 0) {
                p.swingHand(Hand.MAIN_HAND, true);
                hit(p, s.target, 14);
                particles(w, ParticleTypes.SWEEP_ATTACK, foe.add(0, 1, 0), 3, 0.7);
                particles(w, ParticleTypes.CRIT, foe.add(0, 1, 0), 15, 0.5);
                sound(p, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.7f + (t % 12) * 0.05f);
            }
        } else if (t <= 92) { // отпрыгивает назад на 12 блоков спиной к врагу
            if (t == 76) {
                Vec3d d = s.near.subtract(foe);
                Vec3d away = new Vec3d(d.x, 0, d.z).normalize();
                s.back = s.near;
                for (int i = 1; i <= 12; i++) {
                    Vec3d next = s.near.add(away.multiply(i));
                    if (!w.isSpaceEmpty(p, p.getBoundingBox().offset(next.subtract(p.getPos())))) break;
                    s.back = next;
                }
                s.yaw = (float) Math.toDegrees(Math.atan2(away.z, away.x)) - 90 + 25;
                view(p, 1);
            }
            double k = (t - 75) / 17.0;
            move(p, s.near.add(s.back.subtract(s.near).multiply(k)).add(0, Math.sin(k * Math.PI) * 2.5, 0), s.yaw);
        } else { // лицо с горящим глазом, за спиной спускается НЛО
            move(p, s.back, s.yaw);
            if (t == 93) view(p, 2);
            if (t < 150) {
                Vec3d look = Vec3d.fromPolar(0, s.yaw);
                Vec3d eye = s.back.add(0, p.getStandingEyeHeight() + 0.05, 0).add(look.multiply(0.35))
                        .add(new Vec3d(-look.z, 0, look.x).multiply(0.13));
                dust(w, eye, 0.1f, 1f, 0.1f);
                particles(w, ParticleTypes.HAPPY_VILLAGER, eye.add(0, 0.12, 0), 1, 0.04);
            }
            if (t == 115) {
                FxEntity ufo = CyberPython.FX.create(w);
                ufo.start(p, s.target, foe.add(0, 20, 0), true);
                w.spawnEntity(ufo);
                sound(p, SoundEvents.BLOCK_BEACON_ACTIVATE, 0.5f);
            }
            if (t > 150 && t < 170) for (double y = 0; y < 8; y += 0.5) dust(w, foe.add(0, y, 0), 0.3f, 1f, 0.3f);
            if (t == 170) blast(p, foe);
        }
    }

    private static void blast(ServerPlayerEntity p, Vec3d at) {
        ServerWorld w = p.getWorld();
        for (LivingEntity e : Gear.targets(p, new net.minecraft.util.math.Box(at, at).expand(4)))
            if (e.getPos().distanceTo(at) <= 4.5) hit(p, e, 160);
        for (double y = 0; y < 7; y += 0.35) { // ножка и шляпка гриба
            double r = y < 4.5 ? 0.9 : 4 * Math.sin((y - 4.5) / 2.5 * Math.PI * 0.8 + 0.5);
            for (int i = 0; i < 24; i++) {
                double a = i * Math.PI / 12 + y;
                dust(w, at.add(Math.cos(a) * r, y, Math.sin(a) * r), 0.15f, 1f, 0.1f);
            }
        }
        particles(w, ParticleTypes.EXPLOSION_EMITTER, at.add(0, 1, 0), 3, 1.5);
        particles(w, ParticleTypes.SOUL_FIRE_FLAME, at.add(0, 0.5, 0), 150, 2.5);
        sound(p, SoundEvents.ENTITY_GENERIC_EXPLODE, 0.5f);
        sound(p, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 0.8f);
    }

    private static void end(ServerPlayerEntity p) {
        SCENES.remove(p.getUuid());
        p.removeStatusEffect(StatusEffects.RESISTANCE);
        view(p, 0);
    }
    private static void move(ServerPlayerEntity p, Vec3d at, float yaw) {
        p.networkHandler.requestTeleport(at.x, at.y, at.z, yaw, 5);
        p.fallDistance = 0;
    }
    private static void view(ServerPlayerEntity p, int perspective) {
        var buf = PacketByteBufs.create();
        buf.writeInt(perspective);
        ServerPlayNetworking.send(p, VIEW, buf);
    }
    private static void hit(ServerPlayerEntity p, LivingEntity e, float dmg) {
        e.timeUntilRegen = 0;
        e.damage(DamageSource.player(p), dmg);
    }
    private static void sound(ServerPlayerEntity p, SoundEvent s, float pitch) {
        p.world.playSound(null, p.getX(), p.getY(), p.getZ(), s, p.getSoundCategory(), 2f, pitch);
    }
    private static void dust(ServerWorld w, Vec3d at, float r, float g, float b) {
        particles(w, new DustParticleEffect(new Vec3f(r, g, b), 1.5f), at, 1, 0);
    }
    private static void particles(ServerWorld w, ParticleEffect fx, Vec3d at, int n, double spread) {
        w.spawnParticles(fx, at.x, at.y, at.z, n, spread, spread, spread, 0.02);
    }
}
