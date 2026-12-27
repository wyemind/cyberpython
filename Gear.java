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

    public static final Item AXE = new SwordItem(ToolMaterials.NETHERITE, 27, -3.0f, settings()) {
        @Override public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
            ItemStack stack = user.getStackInHand(hand);
            if (user.getItemCooldownManager().isCoolingDown(this) || SPINS.containsKey(user.getUuid()))
                return TypedActionResult.pass(stack);
            if (user instanceof ServerPlayerEntity p) {
                SPINS.put(p.getUuid(), 240);
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 240, 2));
                sendSpin(p, 240);
            }
            return TypedActionResult.success(stack, world.isClient);
        }
    };

    // ЛКМ: левый кинжал (яд), ПКМ по цели: правый (огонь)
    public static final Item DAGGERS = new SwordItem(ToolMaterials.NETHERITE, 13, -1.4f, settings()) {
        @Override public boolean postHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            if (!attacker.world.isClient) POISON.put(target, 200);
            return super.postHit(stack, target, attacker);
        }
        // ПКМ: правый кинжал (огонь), бьёт по дуге даже без цели
        @Override public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
            strikeRight(user);
            return TypedActionResult.consume(user.getStackInHand(hand));
        }
        @Override public net.minecraft.util.ActionResult useOnEntity(ItemStack stack, PlayerEntity user,
                                                                     LivingEntity target, Hand hand) {
            strikeRight(user);
            return net.minecraft.util.ActionResult.CONSUME;
        }
    };

    private static void strikeRight(PlayerEntity user) {
        if (user.getItemCooldownManager().isCoolingDown(DAGGERS)) return;
        user.getItemCooldownManager().set(DAGGERS, 10);
        if (user.world.isClient) user.swingHand(Hand.OFF_HAND); // миксин переводит в правую
        else for (LivingEntity e : cone(user, 5)) {
            e.timeUntilRegen = 0;
            e.damage(DamageSource.player(user), 18);
            e.setOnFireFor(5);
            spawn((ServerWorld) user.world, ParticleTypes.FLAME, e.getPos().add(0, e.getHeight() / 2, 0), 20, 0.3);
        }
    }

    public static List<LivingEntity> targets(PlayerEntity user, net.minecraft.util.math.Box box) {
        return user.world.getEntitiesByClass(LivingEntity.class, box, e -> e != user && e.isAlive()
                && !(e instanceof DaggerEntity) && !(e instanceof FxEntity) && !(e instanceof SnakeEntity s && s.state() == SnakeEntity.TAMED));
    }
    private static List<LivingEntity> cone(PlayerEntity user, double range) {
        Vec3d eye = user.getEyePos(), look = user.getRotationVector();
        List<LivingEntity> out = targets(user, user.getBoundingBox().expand(range + 1));
        out.removeIf(e -> {
            net.minecraft.util.math.Box b = e.getBoundingBox();
            Vec3d near = new Vec3d(Math.max(b.minX, Math.min(eye.x, b.maxX)),
                    Math.max(b.minY, Math.min(eye.y, b.maxY)), Math.max(b.minZ, Math.min(eye.z, b.maxZ)));
            Vec3d d = near.subtract(eye), center = b.getCenter().subtract(eye).normalize();
            return d.length() > range || (d.length() > 1.5 && center.dotProduct(look) < 0.45);
        });
        return out;
    }
    public static void poison(LivingEntity e) { POISON.put(e, 200); }

    private static final Map<UUID, Integer> NEXT_SWING = new HashMap<>();
    private static void sweep(ServerPlayerEntity p) {
        boolean axe = p.getMainHandStack().isOf(AXE);
        if (!axe && !p.getMainHandStack().isOf(DAGGERS)) return;
        if (p.age < NEXT_SWING.getOrDefault(p.getUuid(), 0) && NEXT_SWING.get(p.getUuid()) - p.age < 40) return;
        NEXT_SWING.put(p.getUuid(), p.age + (axe ? 18 : 7));
        double range = axe ? 7 : 5;
        for (LivingEntity e : cone(p, range)) {
            e.damage(DamageSource.player(p), axe ? 32 : 18);
            if (!axe) poison(e);
        }
        Vec3d look = p.getRotationVector(), side = new Vec3d(-look.z, 0, look.x).normalize();
        for (int i = -6; i <= 6; i++) { // след удара дугой
            double k = i / 6.0;
            Vec3d q = p.getEyePos().add(look.multiply((axe ? 3.5 : 2.2) * (1 - k * k * 0.35)))
                    .add(side.multiply(k * (axe ? 3 : 1.6))).add(0, -0.5 - k * 0.4, 0);
            if (axe) dust(p.getWorld(), q, 0.2f, 1f, 0.3f); else dust(p.getWorld(), q, 0.2f, 0.5f, 1f);
            if (i % 3 == 0) spawn(p.getWorld(), ParticleTypes.SWEEP_ATTACK, q, 1, 0);
        }
        p.world.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,
                p.getSoundCategory(), 1.3f, axe ? 0.6f : 1.5f);
    }

    private static float mix(float a, float b, float t) { return a + (b - a) * t; }
    public static float chopArm(float p) {
        return p < 0.4f ? mix(-1.2f, -2.9f, p / 0.4f) : p < 0.65f ? mix(-2.9f, -0.4f, (p - 0.4f) / 0.25f)
                : mix(-0.4f, -0.9f, (p - 0.65f) / 0.35f);
    }
    public static float chopAxe(float p) {
        return p < 0.4f ? mix(180, 125, p / 0.4f) : p < 0.65f ? mix(125, 300, (p - 0.4f) / 0.25f)
                : mix(300, 250, (p - 0.65f) / 0.35f);
    }

    public static final Map<Integer, Integer> CLIENT_SPIN = new java.util.concurrent.ConcurrentHashMap<>();

    private static void sendSpin(ServerPlayerEntity who, int ticks) {
        for (ServerPlayerEntity other : who.getWorld().getPlayers()) {
            var buf = PacketByteBufs.create();
            buf.writeInt(who.getId());
            buf.writeInt(ticks);
            ServerPlayNetworking.send(other, SPIN_VIEW, buf);
        }
    }

    public static final Item DAGGER_LEFT = new Item(new Item.Settings());
    private static final Map<UUID, Integer> WAVES = new HashMap<>();
    private static final Map<UUID, Vec3d> WAVE_AT = new HashMap<>();
    private static final Map<UUID, Integer> SPINS = new HashMap<>();
    private static final Map<UUID, Integer> DASH = new HashMap<>();   // способность кинжалов
    private static final Set<UUID> LANDED = new HashSet<>();
    private static final Map<LivingEntity, Integer> POISON = new HashMap<>();

    private static void add(String name, Item item) {
        Registry.register(Registry.ITEM, new Identifier("cyberpython", name), item);
    }

    public static boolean heavy(ItemStack s) { return s.isOf(AXE) || s.isOf(Reaper.SCYTHE); }

    public static boolean fullArmor(PlayerEntity p) {
        return p.getEquippedStack(EquipmentSlot.HEAD).isOf(HELMET) && p.getEquippedStack(EquipmentSlot.CHEST).isOf(CHEST)
                && p.getEquippedStack(EquipmentSlot.LEGS).isOf(LEGS) && p.getEquippedStack(EquipmentSlot.FEET).isOf(BOOTS);
    }

    public static void register() {
        add("cyber_helmet", HELMET); add("cyber_chestplate", CHEST);
        add("cyber_leggings", LEGS); add("cyber_boots", BOOTS);
        add("dagger_left", DAGGER_LEFT);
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
        if (id == 12) sweep(p);
        if (id == 14 && p.getMainHandStack().isOf(DAGGERS) && !p.getItemCooldownManager().isCoolingDown(DAGGERS)) {
            p.getItemCooldownManager().set(DAGGERS, 60);
            for (boolean left : new boolean[]{true, false}) {
                DaggerEntity d = CyberPython.DAGGER.create(p.world);
                d.launch(p, left);
                p.world.spawnEntity(d);
            }
            p.swingHand(Hand.MAIN_HAND, true);
        }
        if (id == 11 && p.getEquippedStack(EquipmentSlot.LEGS).isOf(LEGS) && !DASH.containsKey(p.getUuid())) {
            DASH.put(p.getUuid(), 1200);
            LANDED.remove(p.getUuid());
            p.addVelocity(0, 1.3, 0);
            p.velocityModified = true;
            spawn(p.getWorld(), ParticleTypes.FLAME, p.getPos(), 80, 0.8);
            spawn(p.getWorld(), ParticleTypes.CAMPFIRE_COSY_SMOKE, p.getPos(), 20, 0.6);
            p.world.playSound(null, p.getX(), p.getY(), p.getZ(),
                    SoundEvents.ENTITY_BLAZE_SHOOT, p.getSoundCategory(), 1.5f, 0.7f);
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

        StatusEffectInstance hp = p.getStatusEffect(StatusEffects.HEALTH_BOOST);
        boolean ours = hp != null && hp.getAmplifier() == 4 && hp.getDuration() > 100000;
        if (fullArmor(p)) {
            if (hp == null) {
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.HEALTH_BOOST, Integer.MAX_VALUE, 4, false, false));
                p.heal(20);
            }
            if (p.age % 40 == 0) {
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 100, 2, false, false));
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 100, 1, false, false));
            }
        } else if (ours) p.removeStatusEffect(StatusEffects.HEALTH_BOOST);

        Integer spin = SPINS.get(id);
        if (spin != null) {
            Vec3d c = p.getPos();
            for (int arm = 0; arm < 4; arm++) for (int k = 1; k <= 8; k++) { // четыре закрученных рукава
                double a = spin * 0.55 + arm * Math.PI / 2 + k * 0.22, r = k * 0.75;
                Vec3d q = c.add(Math.cos(a) * r, 0.9 + Math.sin(a * 2) * 0.2, Math.sin(a) * r);
                dust(w, q, 0.1f, 1f, arm % 2 == 0 ? 0.2f : 0.7f);
                if (k == 8) spawn(w, ParticleTypes.SOUL_FIRE_FLAME, q, 2, 0.1);
                if (k == 4 && spin % 3 == 0) spawn(w, ParticleTypes.SWEEP_ATTACK, q, 1, 0);
            }
            double h = (240 - spin) % 30 / 10.0; // поднимающаяся воронка
            for (int i = 0; i < 12; i++) {
                double a = i * Math.PI / 6 + spin * 0.3;
                spawn(w, ParticleTypes.ELECTRIC_SPARK, c.add(Math.cos(a) * (1.5 + h), h, Math.sin(a) * (1.5 + h)), 1, 0);
            }
            if (spin % 8 == 0) p.world.playSound(null, p.getX(), p.getY(), p.getZ(),
                    SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, p.getSoundCategory(), 1.5f, 0.6f);
            if (spin % 30 == 15) // 8 ударов по 5 = 40 урона, радиус 6 блоков
                for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, p.getBoundingBox().expand(6),
                        x -> x != p && x.isAlive())) e.damage(DamageSource.player(p), 15);
            if (spin <= 1 || !p.isAlive() || !p.getMainHandStack().isOf(AXE)) {
                SPINS.remove(id);
                sendSpin(p, 0);
                p.getItemCooldownManager().set(AXE, 400); // перезарядка после кручения
            } else SPINS.put(id, spin - 1);
        }

        Integer wave = WAVES.get(id);
        if (wave != null) { // ударная волна после приземления
            double r = wave * 0.6;
            for (int i = 0; i < 40; i++) {
                double a = i * Math.PI / 20;
                Vec3d q = WAVE_AT.get(id).add(Math.cos(a) * r, 0.2, Math.sin(a) * r);
                spawn(w, ParticleTypes.FLAME, q, 2, 0.1);
                if (i % 2 == 0) dust(w, q.add(0, 0.6, 0), 1f, 0.8f, 0.1f);
                if (i % 4 == 0) spawn(w, ParticleTypes.LAVA, q, 1, 0);
            }
            if (wave >= 10) WAVES.remove(id); else WAVES.put(id, wave + 1);
        }

        Integer dash = DASH.get(id);
        if (dash != null) {
            p.fallDistance = 0;
            if (!LANDED.contains(id) && !p.isOnGround()) { // двухцветный след в полёте
                double s = dash * 0.6;
                dust(w, p.getPos().add(Math.cos(s) * 0.8, 0.8, Math.sin(s) * 0.8), 0.15f, 0.5f, 1f);
                dust(w, p.getPos().add(-Math.cos(s) * 0.8, 0.8, -Math.sin(s) * 0.8), 1f, 0.85f, 0.1f);
                spawn(w, ParticleTypes.END_ROD, p.getPos(), 1, 0.2);
            }
            if (dash < 1190 && p.isOnGround() && LANDED.add(id)) { // приземление: огненный круг
                WAVES.put(id, 1);
                WAVE_AT.put(id, p.getPos());
                spawn(w, ParticleTypes.EXPLOSION_EMITTER, p.getPos(), 1, 0);
                p.world.playSound(null, p.getX(), p.getY(), p.getZ(),
                        SoundEvents.ENTITY_GENERIC_EXPLODE, p.getSoundCategory(), 1.5f, 0.8f);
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
