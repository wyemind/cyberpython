package cyberpython;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Мини-змейка (UFO=false) или НЛО (UFO=true). */
public class FxEntity extends MobEntity {
    private static final TrackedData<Integer> KIND = DataTracker.registerData(FxEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> OWNER = DataTracker.registerData(FxEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private PlayerEntity owner;
    private LivingEntity target;
    private int life;
    private double lane;
    private Vec3d across = Vec3d.ZERO;
    public float face; // поворот на клиенте по движению

    public void lane(double lane, Vec3d across) { this.lane = lane; this.across = across; }

    public FxEntity(EntityType<? extends MobEntity> type, World world) {
        super(type, world);
        noClip = true;
        setNoGravity(true);
    }
    public static DefaultAttributeContainer.Builder attributes() { return MobEntity.createMobAttributes(); }

    @Override protected void initDataTracker() {
        super.initDataTracker();
        dataTracker.startTracking(KIND, 0);
        dataTracker.startTracking(OWNER, -1);
    }
    public boolean ufo() { return dataTracker.get(KIND) == 1; }
    public boolean stage() { return dataTracker.get(KIND) == 2; }
    public int ownerId() { return dataTracker.get(OWNER); }

    public void stage(PlayerEntity owner, Vec3d at) {
        this.owner = owner;
        dataTracker.set(KIND, 2);
        dataTracker.set(OWNER, owner.getId());
        refreshPositionAndAngles(at.x, at.y, at.z, 0, 0);
    }

    public void start(PlayerEntity owner, LivingEntity target, Vec3d at, boolean ufo) {
        this.owner = owner;
        this.target = target;
        dataTracker.set(KIND, ufo ? 1 : 0);
        refreshPositionAndAngles(at.x, at.y, at.z, 0, 0);
    }

    @Override public void tick() {
        super.tick();
        if (world.isClient) return;
        if (owner == null || ++life > (stage() ? 188 : ufo() ? 75 : 120)) { discard(); return; }
        if (stage()) return;
        if (ufo()) { // медленно спускается с неба
            if (life < 55) setPosition(getX(), getY() - 0.2, getZ());
            return;
        }
        if (target == null || !target.isAlive()) { discard(); return; }
        Vec3d to = target.getPos().subtract(getPos());
        double flat = Math.hypot(to.x, to.z);
        Vec3d goal = target.getPos().add(across.multiply(lane * Math.min(1, flat / 6))).subtract(getPos());
        Vec3d step = new Vec3d(goal.x, 0, goal.z);
        Vec3d next = flat > 1 ? getPos().add(step.normalize().multiply(0.4)) : getPos();
        // держимся на земле: вверх по препятствиям, вниз с уступов
        net.minecraft.util.math.BlockPos pos = new net.minecraft.util.math.BlockPos(next);
        if (!world.getBlockState(pos).getCollisionShape(world, pos).isEmpty()) next = next.add(0, 0.5, 0);
        else if (world.getBlockState(pos.down()).getCollisionShape(world, pos.down()).isEmpty()) next = next.add(0, -0.5, 0);
        else next = new Vec3d(next.x, Math.floor(next.y + 0.01), next.z);
        setPosition(next.x, next.y, next.z);
        ((ServerWorld) world).spawnParticles(ParticleTypes.FLAME, next.x, next.y, next.z, 2, 0.1, 0.1, 0.1, 0.01);
        if (flat < 1.8 && life % 10 == 0) {
            target.timeUntilRegen = 0;
            target.damage(DamageSource.player(owner), 8);
            target.setOnFireFor(4);
        }
    }

    @Override public boolean damage(DamageSource source, float amount) { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean collides() { return false; }
    @Override public boolean shouldSave() { return false; }
}
