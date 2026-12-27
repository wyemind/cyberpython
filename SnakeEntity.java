package cyberpython;

import java.util.*;
import net.minecraft.entity.*;
import net.minecraft.entity.ItemEntity;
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
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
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
            MINES = 7, STUN = 8, RAIN = 9, TOWER = 10, WHEEL = 11, DRONES = 12, TAMED = 13, SHIFT = 14, EMERGE = 15;
    private BlockPos lair; // центр черепа
    private static final TrackedData<BlockPos> BEAM = DataTracker.registerData(SnakeEntity.class, TrackedDataHandlerRegistry.BLOCK_POS);
    public int stateStart, prevState, shownState;
    private static final TrackedData<Integer> FORM = DataTracker.registerData(SnakeEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private int rage, rageReady, formTicks;
    private int beamTicks;
    private int[] order;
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

    // Ванильный лимит здоровья 1024, поэтому 1000 HP + урон x0.5 = 2000 эффективных
    public static DefaultAttributeContainer.Builder attributes() {
        return HostileEntity.createHostileAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 1000)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.3)
                .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 1)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 48);
    }

    @Override protected void initDataTracker() {
        super.initDataTracker();
        dataTracker.startTracking(STATE, IDLE);
        dataTracker.startTracking(BLUE, false);
        dataTracker.startTracking(BEAM, BlockPos.ORIGIN);
        dataTracker.startTracking(FORM, 0);
    }
    public void setLair(BlockPos skull) {
        lair = skull;
        refreshPositionAndAngles(skull.getX() + 0.5, skull.getY(), skull.getZ() - 13, 0, 0);
    }

    /** Путь: за черепом -> в затылок -> из пасти -> назад внутрь -> из глаза -> на землю. */
    static final double[][] PATH = {{0, 0, -13}, {0, 0, -7}, {0, 0, 0}, {0, 0, 6}, {0, 0, 9.5},
            {3, 0, 6}, {3.5, 0, -3}, {3, 1.8, 0}, {2, 4, 4}, {0, 4, 6}, {-3, 2.5, 8}, {-6, 0.8, 10}, {-4, 0, 14}, {0, 0, 17}};

    private void emerge() {
        double total = 0; // равномерная скорость по всей длине пути
        double[] len = new double[PATH.length - 1];
        for (int n = 0; n < len.length; n++) {
            len[n] = new Vec3d(PATH[n + 1][0] - PATH[n][0], PATH[n + 1][1] - PATH[n][1], PATH[n + 1][2] - PATH[n][2]).length();
            total += len[n];
        }
        double left = Math.min(1, time / 220.0) * total;
        int i = 0;
        while (i < len.length - 1 && left > len[i]) left -= len[i++];
        double f = Math.min(1, left / len[i]);
        double[] a = PATH[i], b = PATH[i + 1];
        Vec3d to = new Vec3d(lair.getX() + 0.5 + a[0] + (b[0] - a[0]) * f, lair.getY() + a[1] + (b[1] - a[1]) * f,
                lair.getZ() + 0.5 + a[2] + (b[2] - a[2]) * f);
        face(to.add(to.subtract(getPos())));
        setPosition(to.x, to.y, to.z);
        setVelocity(Vec3d.ZERO);
        if (time == 80 || time == 170) playSound(SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 4, 0.6f);
        if (time < 225) return;
        noClip = false;
        setNoGravity(false);
        lair = null;
        if (world.getPlayerByUuid(talker) instanceof ServerPlayerEntity p) {
            face(p.getPos());
            topic = -1; step = 0; mistake = false;
            setState(TALK);
            ask(p);
        } else setState(IDLE);
    }

    public final java.util.ArrayDeque<Vec3d> trail = new java.util.ArrayDeque<>();
    @Override public void tick() {
        super.tick();
        if (world.isClient) {
            if (state() == EMERGE) {
                trail.addFirst(getPos());
                while (trail.size() > 90) trail.removeLast();
            } else trail.clear();
        }
    }

    public int visual() { int f = dataTracker.get(FORM); return f != 0 ? f : state(); }
    public BlockPos beamEnd() { return dataTracker.get(BEAM); }
    @Override public void onTrackedDataSet(TrackedData<?> data) {
        super.onTrackedDataSet(data);
        if (STATE.equals(data) || FORM.equals(data)) {
            stateStart = age;
            prevState = shownState;
            shownState = visual();
        }
    }
    public int state() { return dataTracker.get(STATE); }
    public boolean blue() { return dataTracker.get(BLUE); }
    private void setState(int s) { dataTracker.set(STATE, s); dataTracker.set(BEAM, BlockPos.ORIGIN); time = 0; }

    @Override protected void mobTick() {
        super.mobTick();
        time++;
        if (cooldown > 0) cooldown--;
        bar.setPercent(getHealth() / getMaxHealth());
        tickMines();
        int s = state();
        if (s == TAMED) {
            bar.setVisible(false);
            tickRage();
            if (beamTicks > 0 && --beamTicks == 0) dataTracker.set(BEAM, BlockPos.ORIGIN);
            return;
        }
        if (s == SHIFT) { // переход во вторую фазу, неуязвимость
            getNavigation().stop();
            if (time == 2) for (ServerPlayerEntity near : ((ServerWorld) world).getPlayers())
                if (distanceTo(near) < 32) Cine.play(near, Cine.SHIFT, this, null, 98);
            ring(6 - time % 30 * 0.18, ParticleTypes.SOUL_FIRE_FLAME);
            particles(ParticleTypes.ELECTRIC_SPARK, getPos().add(0, 2, 0), 15, 2);
            if (time % 20 == 1) playSound(SoundEvents.BLOCK_BEACON_POWER_SELECT, 3, 0.5f + time / 100f);
            if (time > 100) {
                dataTracker.set(BLUE, true);
                bar.setColor(BossBar.Color.BLUE);
                playSound(SoundEvents.ENTITY_WITHER_SPAWN, 3, 1);
                particles(ParticleTypes.EXPLOSION_EMITTER, getPos().add(0, 2, 0), 3, 2);
                setState(WALK);
            }
            return;
        }

        ServerPlayerEntity p = nearest();
        if (s == EMERGE) { emerge(); return; }
        if (s == IDLE && lair != null) { // ждёт за черепом
            Vec3d front = Vec3d.ofCenter(lair).add(0, 0, 20);
            for (ServerPlayerEntity near : ((ServerWorld) world).getPlayers()) {
                if (near.isSpectator() || near.getPos().distanceTo(front) > 24) continue;
                talker = near.getUuid();
                noClip = true;
                setNoGravity(true);
                setState(EMERGE);
                Cine.play(near, Cine.EMERGE, this, this, 225);
                break;
            }
            return;
        }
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
                if (time < 30) { // заряд: прицел следит за игроком
                    aim = p.getPos().add(0, 1, 0);
                    beam(tail(), aim, ParticleTypes.END_ROD, 0);
                    particles(ParticleTypes.SOUL_FIRE_FLAME, tail(), 6, (30 - time) * 0.05);
                    if (time % 6 == 0) playSound(SoundEvents.BLOCK_NOTE_BLOCK_BIT, 2, 0.5f + time / 20f);
                } else if (time < 50) {
                    if (time == 30) {
                        dataTracker.set(BEAM, new BlockPos(aim));
                        playSound(SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, 3, 1.6f);
                    }
                    beam(tail(), aim, ParticleTypes.ELECTRIC_SPARK, 5);
                    particles(ParticleTypes.EXPLOSION, aim, 1, 0.8);
                } else next();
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
                if (time == 5) for (int k = 0; k < 4; k++) {
                    DroneEntity d = CyberPython.DRONE.create(world);
                    d.init(this, k);
                    d.refreshPositionAndAngles(getX(), getY() + 4, getZ(), 0, 0);
                    world.spawnEntity(d);
                }
                if (time > 60) next();
            }
        }
    }

    private void tickRage() {
        if (rageReady > 0) rageReady--;
        if (formTicks > 0 && --formTicks == 0) dataTracker.set(FORM, 0);
        if (rage > 0) {
            if (--rage == 0) {
                dataTracker.set(BLUE, false);
                dataTracker.set(FORM, 0);
            } else if (rage % 3 == 0) particles(ParticleTypes.SOUL_FIRE_FLAME, getPos().add(0, 2, 0), 3, 1.5);
        }
        int form = dataTracker.get(FORM);
        if (form == WHEEL && age % 5 == 0) area(3.5, 14);
        if (form == TOWER && age % 25 == 0) {
            LivingEntity foe = null;
            for (LivingEntity e : around(24))
                if (e instanceof HostileEntity && (foe == null || distanceTo(e) < distanceTo(foe))) foe = e;
            if (foe != null) lightning(foe.getPos());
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
            if (time == 2) Cine.play(p, Cine.INTRO, this, null, 98);
            if (time == 10) title(p, "СИСТЕМА ПРОБУЖДАЕТСЯ");
            if (time == 50) { title(p, "КИБЕР-ПИТОН"); playSound(SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 3, 0.7f); }
            if (time < 100) particles(ParticleTypes.ELECTRIC_SPARK, getPos().add(0, 2, 0), 5, 2);
            else { setState(TALK); topic = -1; step = 0; mistake = false; ask(p); }
        } else if (time > 600) fight(p, "Молчание тоже ответ.");
    }

    private String[] question() {
        return step <= 3 ? Dialogue.CHAINS[topic][step - 1] : Dialogue.FINAL[step - 4];
    }

    private void ask(ServerPlayerEntity p) {
        String[] options = topic < 0 ? Dialogue.TOPICS : Arrays.copyOfRange(question(), 1, question().length);
        String q = topic < 0 ? Dialogue.INTRO : question()[0];
        p.sendMessage(new LiteralText("\n[Питон] " + q).formatted(Formatting.GOLD), false);
        order = new int[options.length];
        for (int i = 0; i < order.length; i++) { // перемешиваем варианты
            int k = random.nextInt(i + 1);
            order[i] = order[k];
            order[k] = i;
        }
        for (int i : order) {
            String cmd = "/snakesay " + getId() + " " + step + " " + i;
            p.sendMessage(new LiteralText("  > " + options[i]).styled(st -> st
                    .withColor(Formatting.AQUA)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, cmd))), false);
        }
    }

    public void answer(ServerPlayerEntity p, int atStep, int a) {
        if (state() != TALK || !p.getUuid().equals(talker) || atStep != step || a >= order.length) return;
        if (topic < 0) {
            topic = a;
            mistake = a != Dialogue.PATH;
        } else if (a != (step <= 3 ? Dialogue.CORRECT[step - 1] : Dialogue.FINAL_CORRECT[step - 4])) mistake = true;
        time = 0;
        if (++step <= 5) ask(p);
        else if (mistake) fight(p, "Ошибочный ответ. Протокол уничтожения.");
        else if (!Gear.fullArmor(p)) fight(p, "Слова верны, но на тебе нет следов моих соратников. Докажи силу!");
        else if (TamedState.has(p.getServer(), p.getUuid())) fight(p, "От тебя пахнет другой змеёй. Двоих не будет.");
        else {
            owner = p.getUuid();
            TamedState.set(p.getServer(), owner, true);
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
        if (world.isClient || source == DamageSource.OUT_OF_WORLD) return super.damage(source, amount);
        int s = state();
        if (s == IDLE || s == CUTSCENE || s == TALK || s == TAMED || s == SHIFT || s == EMERGE) return false;
        if (source.getAttacker() == this || source.getAttacker() instanceof DroneEntity) return false;
        amount *= s == STUN ? 1.0f : 0.5f; // в перегрузке урон двойной
        float half = getMaxHealth() / 2;
        if (!blue()) amount = Math.min(amount, Math.max(0, getHealth() - half)); // нельзя пробить 50%
        boolean hurt = amount > 0 && super.damage(source, amount);
        if (!blue() && getHealth() <= half + 0.01f) {
            getNavigation().stop();
            mines.clear();
            attacks = 0;
            setState(SHIFT);
        }
        return hurt;
    }

    // смерть: змея разбирается с хвоста, с каждой части падает чешуйка
    @Override protected void updatePostDeath() {
        deathTime++;
        if (world.isClient) return;
        if (deathTime % 12 == 0 && deathTime <= 144) {
            double k = deathTime / 144.0;
            Vec3d at = tail().add(getPos().add(0, 2, 0).subtract(tail()).multiply(k));
            ItemEntity item = new ItemEntity(world, at.x, at.y, at.z, new ItemStack(CyberPython.SCALE));
            item.setInvulnerable(true);
            world.spawnEntity(item);
            particles(ParticleTypes.EXPLOSION, at, 2, 0.4);
            particles(ParticleTypes.ELECTRIC_SPARK, at, 25, 0.7);
            playSound(SoundEvents.ITEM_ARMOR_EQUIP_NETHERITE, 2, 0.6f);
        }
        if (deathTime == 150 && random.nextFloat() < 0.1f) {
            ItemEntity fang = dropStack(new ItemStack(Reaper.FANG));
            if (fang != null) { fang.setInvulnerable(true); fang.setGlowing(true); }
        }
        if (deathTime >= 165) remove(Entity.RemovalReason.KILLED);
    }

    @Override public void onDeath(DamageSource source) {
        super.onDeath(source);
        if (!world.isClient) {
            mines.clear();
            bar.setPercent(0);
            dataTracker.set(BEAM, BlockPos.ORIGIN);
            if (owner != null) TamedState.set(((ServerWorld) world).getServer(), owner, false);
        }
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
    @Override public double getMountedHeightOffset() {
        return visual() == TOWER ? 8.6 : visual() == WHEEL ? 6.0 : 3.0;
    }

    @Override public void travel(Vec3d input) {
        if (hasPassengers() && getPrimaryPassenger() instanceof PlayerEntity rider) {
            setYaw(rider.getYaw());
            prevYaw = getYaw();
            bodyYaw = headYaw = getYaw();
            if (isLogicalSideForUpdatingMovement()) {
                int form = dataTracker.get(FORM);
                setMovementSpeed(form == WHEEL ? 0.8f : 0.35f);
                super.travel(form == TOWER ? new Vec3d(0, input.y, 0)
                        : new Vec3d(rider.sidewaysSpeed * 0.5, input.y, rider.forwardSpeed));
            } else setVelocity(Vec3d.ZERO);
            return;
        }
        super.travel(input);
    }

    public void riderAbility(ServerPlayerEntity rider, int id) {
        if (state() != TAMED || !rider.getUuid().equals(owner)) return;
        if (id == 12) { // укус на ЛКМ
            if (cooldown > 0) return;
            cooldown = 15;
            Vec3d mouth = getPos().add(flat(rider.getRotationVector()).multiply(5)).add(0, 1.5, 0);
            for (LivingEntity e : around(12)) if (e.getPos().distanceTo(mouth) < 4) hit(e, 24);
            particles(ParticleTypes.CRIT, mouth, 30, 1);
            playSound(SoundEvents.ENTITY_EVOKER_FANGS_ATTACK, 2, 0.6f);
            return;
        }
        if (id == 3) { // ярость: вторая фаза на 2 минуты
            if (rageReady > 0 || rage > 0) {
                rider.sendMessage(new LiteralText("Ярость перезаряжается: " + rageReady / 20 + " с"), true);
                return;
            }
            rage = 2400;
            rageReady = 6000;
            dataTracker.set(BLUE, true);
            playSound(SoundEvents.ENTITY_WITHER_SPAWN, 2, 1.2f);
            return;
        }
        if (id >= 4) {
            if (rage <= 0) {
                rider.sendMessage(new LiteralText("Только в режиме ярости (J)"), true);
                return;
            }
            if (id == 6) {
                if (cooldown > 0) return;
                cooldown = 300;
                for (int k = 0; k < 4; k++) {
                    DroneEntity d = CyberPython.DRONE.create(world);
                    d.init(this, k);
                    d.refreshPositionAndAngles(getX(), getY() + 4, getZ(), 0, 0);
                    world.spawnEntity(d);
                }
                return;
            }
            int form = id == 4 ? WHEEL : TOWER;
            boolean off = dataTracker.get(FORM) == form;
            dataTracker.set(FORM, off ? 0 : form);
            formTicks = off ? 0 : 300;
            return;
        }
        if (cooldown > 0) return;
        cooldown = 100;
        Vec3d look = rider.getRotationVector();
        if (id == 0) {
            Vec3d from = rider.getEyePos(), to = from.add(look.multiply(30));
            beam(from.add(look), to, ParticleTypes.SOUL_FIRE_FLAME, 0);
            dataTracker.set(BEAM, new BlockPos(to));
            beamTicks = 12;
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
                e -> e != this && !(e instanceof DroneEntity) && e.isAlive() && !e.getUuid().equals(owner));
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
        if (lair != null) nbt.putLong("Lair", lair.asLong());
        if (owner != null) nbt.putUuid("SnakeOwner", owner);
    }
    @Override public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        dataTracker.set(BLUE, nbt.getBoolean("Blue"));
        if (nbt.contains("Lair")) lair = BlockPos.fromLong(nbt.getLong("Lair"));
        if (blue()) bar.setColor(BossBar.Color.BLUE);
        if (nbt.containsUuid("SnakeOwner")) { owner = nbt.getUuid("SnakeOwner"); setState(TAMED); }
    }
}
