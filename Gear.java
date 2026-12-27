package cyberpython;

import java.util.*;
import net.fabricmc.fabric.api.entity.event.v1.FabricElytraItem;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.item.*;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.recipe.Ingredient;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.LiteralText;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3f;
import net.minecraft.util.registry.Registry;
import net.minecraft.world.World;

/** Оружие и броня из чешуек. */
public class Gear {
    public static final Identifier SPIN_VIEW = new Identifier("cyberpython", "spin_view");

    private static final ArmorMaterial CYBER = new ArmorMaterial() {
        // порядок слотов: ботинки, штаны, нагрудник, шлем
        public int getDurability(EquipmentSlot s) { return new int[]{720, 830, 890, 610}[s.getEntitySlotId()]; }
        public int getProtectionAmount(EquipmentSlot s) { return new int[]{5, 9, 12, 5}[s.getEntitySlotId()]; }
        public int getEnchantability() { return 20; }
        public SoundEvent getEquipSound() { return SoundEvents.ITEM_ARMOR_EQUIP_NETHERITE; }
        public Ingredient getRepairIngredient() { return Ingredient.ofItems(CyberPython.SCALE); }
        public String getName() { return "cyber"; }
        public float getToughness() { return 4.5f; }
        public float getKnockbackResistance() { return 0.15f; }
    };

    private static class Chest extends ArmorItem implements FabricElytraItem {
        Chest(Settings s) { super(CYBER, EquipmentSlot.CHEST, s); }
    }

    private static Item.Settings settings() { return new Item.Settings().group(ItemGroup.COMBAT).fireproof(); }

    public static final Item HELMET = new ArmorItem(CYBER, EquipmentSlot.HEAD, settings());
    public static final Item CHEST = new Chest(settings());
    public static final Item LEGS = new ArmorItem(CYBER, EquipmentSlot.LEGS, settings());
    public static final Item BOOTS = new ArmorItem(CYBER, EquipmentSlot.FEET, settings());

    public static final Item AXE = new SwordItem(ToolMaterials.NETHERITE, 7, -3.0f, settings()) {
        @Override public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
            ItemStack stack = user.getStackInHand(hand);
            if (user.getItemCooldownManager().isCoolingDown(this)) return TypedActionResult.pass(stack);
            user.getItemCooldownManager().set(this, 400);
            if (user instanceof ServerPlayerEntity p) {
                SPINS.put(p.getUuid(), 240);
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 240, 2));
                ServerPlayNetworking.send(p, SPIN_VIEW, PacketByteBufs.create());
            }
            return TypedActionResult.success(stack, world.isClient);
        }
    };

    // ЛКМ: левый кинжал (яд), ПКМ по цели: правый (огонь)
    public static final Item DAGGERS = new SwordItem(ToolMaterials.NETHERITE, 3, -1.8f, settings()) {
        @Override public boolean postHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            if (!attacker.world.isClient) POISON.put(target, 200);
            return super.postHit(stack, target, attacker);
        }
        @Override public net.minecraft.util.ActionResult useOnEntity(ItemStack stack, PlayerEntity user,
                                                                     LivingEntity target, Hand hand) {
            if (user.getItemCooldownManager().isCoolingDown(this)) return net.minecraft.util.ActionResult.PASS;
            user.getItemCooldownManager().set(this, 12);
            if (!user.world.isClient) {
                target.damage(DamageSource.player(user), 9);
                target.setOnFireFor(5);
            }
            user.swingHand(hand, true);
            return net.minecraft.util.ActionResult.success(user.world.isClient);
        }
    };

    private static final Map<UUID, Integer> SPINS = new HashMap<>();
    private static final Map<UUID, Integer> DASH = new HashMap<>();   // способность кинжалов
    private static final Set<UUID> LANDED = new HashSet<>();
    private static final Map<LivingEntity, Integer> POISON = new HashMap<>();

    private static void add(String name, Item item) {
        Registry.register(Registry.ITEM, new Identifier("cyberpython", name), item);
    }

    public static boolean fullArmor(PlayerEntity p) {
        return p.getEquippedStack(EquipmentSlot.HEAD).isOf(HELMET) && p.getEquippedStack(EquipmentSlot.CHEST).isOf(CHEST)
                && p.getEquippedStack(EquipmentSlot.LEGS).isOf(LEGS) && p.getEquippedStack(EquipmentSlot.FEET).isOf(BOOTS);
    }

    public static void register() {
        add("cyber_helmet", HELMET); add("cyber_chestplate", CHEST);
        add("cyber_leggings", LEGS); add("cyber_boots", BOOTS);
        add("cyber_axe", AXE); add("cyber_daggers", DAGGERS);
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) tick(p);
            for (Iterator<Map.Entry<LivingEntity, Integer>> it = POISON.entrySet().iterator(); it.hasNext();) {
                var e = it.next();
                int left = e.getValue() - 1;
                e.setValue(left);
                if (left % 50 == 0 && e.getKey().isAlive()) e.getKey().damage(DamageSource.MAGIC, 5);
                if (left <= 0 || !e.getKey().isAlive()) it.remove();
            }
        });
    }

    /** id 10: ускорение в полёте, id 11: рывок кинжалов */
    public static void key(ServerPlayerEntity p, int id) {
        if (id == 10 && p.isFallFlying() && p.getEquippedStack(EquipmentSlot.FEET).isOf(BOOTS)) {
            NbtCompound nbt = p.getEquippedStack(EquipmentSlot.FEET).getOrCreateNbt();
            int charges = nbt.contains("Charges") ? nbt.getInt("Charges") : 10;
            if (charges > 0) {
                nbt.putInt("Charges", charges - 1);
                p.world.spawnEntity(new FireworkRocketEntity(p.world, new ItemStack(Items.FIREWORK_ROCKET), p));
            }
            p.sendMessage(new LiteralText("Ускорения: " + Math.max(0, charges - 1) + "/10"), true);
        }
        if (id == 11 && p.getMainHandStack().isOf(DAGGERS) && !DASH.containsKey(p.getUuid())) {
            DASH.put(p.getUuid(), 1200);
            LANDED.remove(p.getUuid());
            p.addVelocity(0, 1.3, 0);
            p.velocityModified = true;
        }
    }

    private static void tick(ServerPlayerEntity p) {
        UUID id = p.getUuid();
        ServerWorld w = p.getWorld();
        ItemStack boots = p.getEquippedStack(EquipmentSlot.FEET);
        // заряд ботинок восстанавливается на земле раз в 30 секунд
        if (boots.isOf(BOOTS) && p.isOnGround() && p.age % 600 == 0 && boots.getOrCreateNbt().contains("Charges")) {
            boots.getNbt().putInt("Charges", Math.min(10, boots.getNbt().getInt("Charges") + 1));
        }

        Integer spin = SPINS.get(id);
        if (spin != null) {
            for (int i = 0; i < 3; i++) {
                double a = spin * 0.9 + i * 2.1;
                dust(w, p.getPos().add(Math.cos(a) * 3, 0.6 + i * 0.4, Math.sin(a) * 3), 0.1f, 1f, 0.2f);
            }
            if (spin % 6 == 0) spawn(w, ParticleTypes.SWEEP_ATTACK, p.getPos().add(0, 1, 0), 4, 1.5);
            if (spin % 60 == 30) // 4 удара по 10 = 40 урона за всё кручение
                for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(3.5),
                        x -> x != p && x.isAlive())) e.damage(DamageSource.player(p), 10);
            if (spin <= 1 || !p.isAlive() || !p.getMainHandStack().isOf(AXE)) SPINS.remove(id);
            else SPINS.put(id, spin - 1);
        }

        Integer dash = DASH.get(id);
        if (dash != null) {
            p.fallDistance = 0;
            if (dash < 1190 && p.isOnGround() && LANDED.add(id)) { // приземление: огненный круг
                for (int i = 0; i < 48; i++) {
                    double a = i * Math.PI / 24;
                    spawn(w, ParticleTypes.FLAME, p.getPos().add(Math.cos(a) * 4, 0.2, Math.sin(a) * 4), 5, 0.2);
                }
                for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(4.5),
                        x -> x != p && x.isAlive())) {
                    e.damage(DamageSource.player(p), 8);
                    e.setOnFireFor(6);
                }
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, dash, 1));
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, dash, 0));
            }
            if (dash <= 1 || !p.isAlive()) DASH.remove(id);
            else DASH.put(id, dash - 1);
        }

        if (p.isFallFlying() && p.getEquippedStack(EquipmentSlot.CHEST).isOf(CHEST) && p.age % 2 == 0) { // крылья
            double r = Math.toRadians(p.getYaw());
            Vec3d side = new Vec3d(Math.cos(r), 0, Math.sin(r));
            Vec3d back = p.getPos().add(Math.sin(r) * 0.4, 0.6, -Math.cos(r) * 0.4);
            double flap = Math.sin(p.age * 0.4) * 0.25;
            for (int s : new int[]{-1, 1}) for (int i = 1; i <= 8; i++) {
                Vec3d q = back.add(side.multiply(s * i * 0.28));
                double top = Math.sin(i / 8.0 * Math.PI) * 0.7 + flap * i / 4.0;
                dust(w, q.add(0, top, 0), 0.1f, 1f, 0.25f);
                dust(w, q.add(0, top - 0.5 + i * 0.04, 0), 0.4f, 1f, 0.5f);
            }
        }
    }

    private static void dust(ServerWorld w, Vec3d p, float r, float g, float b) {
        spawn(w, new DustParticleEffect(new Vec3f(r, g, b), 1.0f), p, 1, 0);
    }
    private static void spawn(ServerWorld w, ParticleEffect fx, Vec3d p, int n, double spread) {
        w.spawnParticles(fx, p.x, p.y, p.z, n, spread, spread, spread, 0);
    }
}
