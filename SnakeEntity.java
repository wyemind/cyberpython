package cyberpython;

import java.util.*;
import net.minecraft.entity.*;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.FireballEntity;
import net.minecraft.entity.projectile.SmallFireballEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.LiteralText;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public class SnakeEntity extends HostileEntity {
    public static final int IDLE = 0, CUTSCENE = 1, TALK = 2, WALK = 3, LASER = 4, SPIN = 5, BITE = 6,
            MINES = 7, STUN = 8, RAIN = 9, TOWER = 10, WHEEL = 11, DRONES = 12, TAMED = 13;
    private static final TrackedData<Integer> STATE = DataTracker.registerData(SnakeEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Boolean> BLUE = DataTracker.registerData(SnakeEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

    private final ServerBossBar bar = new ServerBossBar(new LiteralText("Кибер-Питон"),
            BossBar.Color.YELLOW, BossBar.Style.PROGRESS);
    private final List<Mine> mines = new ArrayList<>();
    private int time, attacks, topic = -1, step, cooldown;
    private boolean mistake;
    private UUID talker, owner;
    private Vec3d aim = Vec3d.ZERO, lock = Vec3d.ZERO;

    private static class Mine { Vec3d pos; int age; Mine(Vec3d p) { pos = p; } }

    public SnakeEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
        setPersistent();
        stepHeight = 1.5f;
    }

    // Ванильный лимит здоровья 1024, поэтому 600 HP + урон x0.5 = 1200 эффективных
    public static DefaultAttributeContainer.Builder attributes() {
        return HostileEntity.createHostileAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 600)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.3)
                .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 1)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 48);
    }

    @Override protected void initDataTracker() {
        super.initDataTracker();
        dataTracker.startTracking(STATE, IDLE);
        dataTracker.startTracking(BLUE, false);
    }
    public int state() { return dataTracker.get(STATE); }
    public boolean blue() { return dataTracker.get(BLUE); }
    private void setState(int s) { dataTracker.set(STATE, s); time = 0; }

    @Override protected void mobTick() {
        super.mobTick();
        time++;
        if (cooldown > 0) cooldown--;
        bar.setPercent(getHealth() / getMaxHealth());
        tickMines();
        int s = state();
        if (s == TAMED) { bar.setVisible(false); return; }

        ServerPlayerEntity p = nearest();
        if (s == IDLE) {
            if (p != null && distanceTo(p) < 24) {
                talker = p.getUuid();
                lock = p.getPos();
                setState(CUTSCENE);
            }
            return;
        }
        if (s == CUTSCENE || s == TALK) { intro(); return; }
        if (p == null) { getNavigation().stop(); setState(WALK); return; }

        if (s != WHEEL && s != TOWER && s != STUN) face(p.getPos());
        switch (s) {
            case WALK -> {
                getNavigation().startMovingTo(p, 1.0);
                if (time > (blue() ? 30 : 50)) choose(p);
            }
            case LASER -> {
                if (time < 30) { aim = p.getPos().add(0, 1, 0); beam(tail(), aim, ParticleTypes.END_ROD, 0); }
                else if (time < 45) beam(tail(), aim, ParticleTypes.SOUL_FIRE_FLAME, 6);
                else next();
            }
            case SPIN -> {
                ring(4, ParticleTypes.SWEEP_ATTACK);
                if (time % 10 == 0) area(5, 8);
                if (time > 60) next();
            }
            case BITE -> {
                if (distanceTo(p) > 5) getNavigation().startMovingTo(p, 1.6);
                else { hit(p, 16); playSound(SoundEvents.ENTITY_EVOKER_FANGS_ATTACK, 2, 0.6f); next(); }
                if (time > 60) next();
            }
            case MINES -> {
                if (time == 15) dropMines(p.getPos());
                if (time > 30) next();
            }
            case STUN -> {
                if (time % 4 == 0) particles(ParticleTypes.ELECTRIC_SPARK, getPos().add(0, 2, 0), 20, 1.5);
                if (time > 100) setState(WALK);
            }
            case RAIN -> {
                if (time % 4 == 0) {
                    Vec3d at = p.getPos().add(random.nextGaussian() * 4, 18, random.nextGaussian() * 4);
                    SmallFireballEntity f = new SmallFireballEntity(world, this, 0, -1, 0);
                    f.setPosition(at.x, at.y, at.z);
                    world.spawnEntity(f);
                }
                if (time > 100) next();
            }
            case TOWER -> {
                getNavigation().stop();
                if (time % 25 == 0) {
                    Vec3d from = getPos().add(0, 6, 0);
                    Vec3d d = p.getPos().add(0, 1, 0).subtract(from).normalize();
                    FireballEntity f = new FireballEntity(world, this, d.x, d.y, d.z, 2);
                    f.setPosition(from.x + d.x * 2.5, from.y, from.z + d.z * 2.5);
                    world.spawnEntity(f);
                }
                if (time % 40 == 0) lock = p.getPos(); // метка: успей отбежать
                if (time % 40 > 0 && time % 40 < 15) particles(ParticleTypes.ELECTRIC_SPARK, lock, 8, 0.5);
                if (time % 40 == 15) lightning(lock);
                if (time > 160) next();
            }
            case WHEEL -> {
                if (time % 40 == 1) { face(p.getPos()); aim = flat(p.getPos().subtract(getPos())); }
                if (time % 40 > 15) {
                    setVelocity(aim.x * 0.9, getVelocity().y, aim.z * 0.9);
                    if (time % 5 == 0) area(2.5, 14);
                }
                if (time > 120) next();
            }
            case DRONES -> {
                getNavigation().startMovingTo(p, 0.8);
                for (int i = 0; i < 4; i++) {
                    double a = time * 0.08 + i * Math.PI / 2;
                    Vec3d drone = p.getPos().add(Math.cos(a) * 5, 3, Math.sin(a) * 5);
                    particles(ParticleTypes.ELECTRIC_SPARK, drone, 3, 0.2);
                    if (time % 40 == i * 10) beam(drone, p.getPos().add(0, 1, 0), ParticleTypes.ELECTRIC_SPARK, 4);
                }
                if (time > 160) next();
            }
        }
    }

    private void choose(PlayerEntity p) {
        getNavigation().stop();
        int[] pool = blue() ? new int[]{LASER, SPIN, BITE, MINES, RAIN, TOWER, WHEEL, DRONES}
                : new int[]{LASER, SPIN, BITE, MINES};
        setState(pool[random.nextInt(pool.length)]);
    }

    private void next() {
        if (++attacks >= 5) { // перегрузка после каждых 5 атак
            attacks = 0;
            getNavigation().stop();
            playSound(SoundEvents.BLOCK_BEACON_DEACTIVATE, 3, 0.6f);
            setState(STUN);
        } else setState(WALK);
    }

    // ---------- катсцена и диалог ----------
    private void intro() {
        getNavigation().stop();
        PlayerEntity found = world.getPlayerByUuid(talker);
        if (!(found instanceof ServerPlayerEntity p) || !p.isAlive() || distanceTo(p) > 48) {
            setState(IDLE);
            return;
        }
        face(p.getPos());
        if (state() == CUTSCENE) {
            Vec3d d = getPos().add(0, 2.5, 0).subtract(lock.add(0, 1.6, 0));
            float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90;
            float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
            p.networkHandler.requestTeleport(lock.x, lock.y, lock.z, yaw, pitch); // камера на змею
            if (time == 10) title(p, "СИСТЕМА ПРОБУЖДАЕТСЯ");
            if (time == 50) { title(p, "КИБЕР-ПИТОН"); playSound(SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 3, 0.7f); }
            if (time < 100) particles(ParticleTypes.ELECTRIC_SPARK, getPos().add(0, 2, 0), 5, 2);
            else { setState(TALK); topic = -1; step = 0; mistake = false; ask(p); }
        } else if (time > 1200) fight(p, "Молчание тоже ответ.");
    }

    private void ask(ServerPlayerEntity p) {
        String q = topic < 0 ? Dialogue.INTRO : Dialogue.CHAINS[topic][step - 1][0];
        p.sendMessage(new LiteralText("\n[Питон] " + q).formatted(Formatting.GOLD), false);
        String[] options = topic < 0 ? Dialogue.TOPICS
                : Arrays.copyOfRange(Dialogue.CHAINS[topic][step - 1], 1, 4);
        for (int i = 0; i < options.length; i++) {
            String cmd = "/snakesay " + getId() + " " + step + " " + i;
            p.sendMessage(new LiteralText("  > " + options[i]).styled(st -> st
                    .withColor(Formatting.AQUA)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, cmd))), false);
        }
    }

    public void answer(ServerPlayerEntity p, int atStep, int a) {
        if (state() != TALK || !p.getUuid().equals(talker) || atStep != step) return;
        if (topic < 0) {
            topic = a;
            mistake = a != Dialogue.PATH;
        } else {
            if (a > 2) return;
            if (a != Dialogue.CORRECT[step - 1]) mistake = true;
        }
        time = 0;
        if (++step <= 3) ask(p);
        else if (mistake) fight(p, "Ошибочный ответ. Протокол уничтожения.");
        else {
            owner = p.getUuid();
            setState(TAMED);
            setHealth(getMaxHealth());
            p.sendMessage(new LiteralText("[Питон] Третий путь... Я выбираю идти с тобой.")
                    .formatted(Formatting.GREEN), false);
        }
    }

    private void fight(ServerPlayerEntity p, String line) {
        p.sendMessage(new LiteralText("[Питон] " + line).formatted(Formatting.RED), false);
        setState(WALK);
    }

    // ---------- урон ----------
    @Override public boolean damage(DamageSource source, float amount) {
        if (source != DamageSource.OUT_OF_WORLD) {
            int s = state();
            if (s == IDLE || s == CUTSCENE || s == TALK || s == TAMED) return false;
            if (source.getAttacker() == this) return false;
            amount *= s == STUN ? 1.0f : 0.5f; // в перегрузке урон двойной
        }
        boolean hurt = super.damage(source, amount);
        if (hurt && !world.isClient && !blue() && getHealth() <= getMaxHealth() / 2 && isAlive()) {
            dataTracker.set(BLUE, true);
            bar.setColor(BossBar.Color.BLUE);
            playSound(SoundEvents.ENTITY_WITHER_SPAWN, 3, 1);
        }
        return hurt;
    }

    // ---------- езда ----------
    @Override protected ActionResult interactMob(PlayerEntity player, Hand hand) {
        if (state() == TAMED && player.getUuid().equals(owner)) {
            if (!world.isClient) player.startRiding(this);
            return ActionResult.success(world.isClient);
        }
        // клиент не знает владельца, решает сервер
        return state() == TAMED && world.isClient ? ActionResult.SUCCESS : ActionResult.PASS;
    }
    @Override public Entity getPrimaryPassenger() { return getFirstPassenger(); }
    @Override public boolean canBeControlledByRider() { return getFirstPassenger() instanceof PlayerEntity; }
    @Override public double getMountedHeightOffset() { return 3.0; }

    @Override public void travel(Vec3d input) {
        if (hasPassengers() && getPrimaryPassenger() instanceof PlayerEntity rider) {
            setYaw(rider.getYaw());
            prevYaw = getYaw();
            bodyYaw = headYaw = getYaw();
            if (isLogicalSideForUpdatingMovement()) {
                setMovementSpeed(0.35f);
                super.travel(new Vec3d(rider.sidewaysSpeed * 0.5, input.y, rider.forwardSpeed));
            } else setVelocity(Vec3d.ZERO);
            return;
        }
        super.travel(input);
    }

    public void riderAbility(ServerPlayerEntity rider, int id) {
        if (state() != TAMED || cooldown > 0 || !rider.getUuid().equals(owner)) return;
        cooldown = 100;
        Vec3d look = rider.getRotationVector();
        if (id == 0) {
            Vec3d from = rider.getEyePos(), to = from.add(look.multiply(30));
            beam(from.add(look), to, ParticleTypes.SOUL_FIRE_FLAME, 0);
            for (LivingEntity e : around(32)) {
                Vec3d c = e.getPos().add(0, e.getHeight() / 2, 0);
                if (e.getBoundingBox().expand(0.6).raycast(from, to).isPresent() || c.distanceTo(from) < 2) hit(e, 20);
            }
        } else if (id == 1) dropMines(getPos().add(flat(look).multiply(10)));
        else { ring(5, ParticleTypes.SWEEP_ATTACK); area(6, 12); }
    }

    // ---------- вспомогательное ----------
    private ServerPlayerEntity nearest() {
        ServerPlayerEntity best = null;
        for (ServerPlayerEntity p : ((ServerWorld) world).getPlayers()) {
            if (p.isAlive() && !p.isCreative() && !p.isSpectator() && distanceTo(p) < 48
                    && (best == null || distanceTo(p) < distanceTo(best))) best = p;
        }
        return best;
    }
    private List<LivingEntity> around(double r) {
        return world.getEntitiesByClass(LivingEntity.class, getBoundingBox().expand(r),
                e -> e != this && e.isAlive() && !e.getUuid().equals(owner));
    }
    private void area(double r, float dmg) {
        for (LivingEntity e : around(r)) hit(e, dmg);
    }
    private void hit(LivingEntity e, float dmg) { e.damage(DamageSource.mob(this), dmg); }

    private void beam(Vec3d from, Vec3d to, ParticleEffect fx, float dmg) {
        Vec3d d = to.subtract(from);
        for (double t = 0; t < 1; t += 0.5 / Math.max(1, d.length())) particles(fx, from.add(d.multiply(t)), 1, 0);
        if (dmg > 0) for (LivingEntity e : around(48))
            if (e.getBoundingBox().expand(0.4).raycast(from, to).isPresent()) hit(e, dmg);
    }
    private void dropMines(Vec3d center) {
        for (int i = 0; i < 6; i++) {
            Vec3d at = center.add(random.nextGaussian() * 3, 0, random.nextGaussian() * 3);
            Vec3d back = getPos().add(0, 3, 0);
            for (double t = 0; t <= 1; t += 0.05) // дуга ракеты
                particles(ParticleTypes.SMOKE, back.add(at.subtract(back).multiply(t)).add(0, Math.sin(t * Math.PI) * 5, 0), 1, 0);
            mines.add(new Mine(at));
        }
    }
    private void tickMines() {
        for (Iterator<Mine> it = mines.iterator(); it.hasNext();) {
            Mine m = it.next();
            if (++m.age % 5 == 0) particles(ParticleTypes.FLAME, m.pos.add(0, 0.2, 0), 2, 0.1);
            if (m.age < 20) continue;
            List<LivingEntity> near = around(48);
            near.removeIf(e -> e.getPos().distanceTo(m.pos) > 2.5);
            if (near.isEmpty() && m.age < 120) continue;
            near.forEach(e -> hit(e, 10));
            particles(ParticleTypes.EXPLOSION, m.pos, 3, 0.5);
            playSound(SoundEvents.ENTITY_GENERIC_EXPLODE, 1, 1.4f);
            it.remove();
        }
    }
    private void lightning(Vec3d at) {
        LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(world);
        bolt.refreshPositionAfterTeleport(at);
        bolt.setCosmetic(true);
        world.spawnEntity(bolt);
        for (LivingEntity e : around(48)) if (e.getPos().distanceTo(at) < 2.5) hit(e, 14);
    }
    private void ring(double r, ParticleEffect fx) {
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8 + time * 0.3;
            particles(fx, getPos().add(Math.cos(a) * r, 1, Math.sin(a) * r), 1, 0);
        }
    }
    private void particles(ParticleEffect fx, Vec3d p, int n, double spread) {
        ((ServerWorld) world).spawnParticles(fx, p.x, p.y, p.z, n, spread, spread, spread, 0);
    }
    private static Vec3d flat(Vec3d v) { return new Vec3d(v.x, 0, v.z).normalize(); }
    private Vec3d tail() {
        return getPos().add(flat(Vec3d.fromPolar(0, bodyYaw)).multiply(-6)).add(0, 3.5, 0);
    }
    private void face(Vec3d p) {
        float yaw = (float) Math.toDegrees(Math.atan2(p.z - getZ(), p.x - getX())) - 90;
        setYaw(yaw);
        bodyYaw = headYaw = yaw;
    }
    private void title(ServerPlayerEntity p, String text) {
        p.networkHandler.sendPacket(new TitleS2CPacket(new LiteralText(text).formatted(Formatting.YELLOW)));
    }

    @Override public void onStartedTrackingBy(ServerPlayerEntity p) { super.onStartedTrackingBy(p); bar.addPlayer(p); }
    @Override public void onStoppedTrackingBy(ServerPlayerEntity p) { super.onStoppedTrackingBy(p); bar.removePlayer(p); }
    @Override public boolean cannotDespawn() { return true; }

    @Override public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putBoolean("Blue", blue());
        if (owner != null) nbt.putUuid("SnakeOwner", owner);
    }
    @Override public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        dataTracker.set(BLUE, nbt.getBoolean("Blue"));
        if (blue()) bar.setColor(BossBar.Color.BLUE);
        if (nbt.containsUuid("SnakeOwner")) { owner = nbt.getUuid("SnakeOwner"); setState(TAMED); }
    }
}
