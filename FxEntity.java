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
    private static final TrackedData<Boolean> UFO = DataTracker.registerData(FxEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private PlayerEntity owner;
    private LivingEntity target;
    private int life;

    public FxEntity(EntityType<? extends MobEntity> type, World world) {
        super(type, world);
        noClip = true;
        setNoGravity(true);
    }
    public static DefaultAttributeContainer.Builder attributes() { return MobEntity.createMobAttributes(); }

    @Override protected void initDataTracker() {
        super.initDataTracker();
        dataTracker.startTracking(UFO, false);
    }
    public boolean ufo() { return dataTracker.get(UFO); }

    public void start(PlayerEntity owner, LivingEntity target, Vec3d at, boolean ufo) {
        this.owner = owner;
        this.target = target;
        dataTracker.set(UFO, ufo);
        refreshPositionAndAngles(at.x, at.y, at.z, 0, 0);
    }

    @Override public void tick() {
        super.tick();
        if (world.isClient) return;
        if (owner == null || ++life > (ufo() ? 75 : 120)) { discard(); return; }
        if (ufo()) { // медленно спускается с неба
            if (life < 55) setPosition(getX(), getY() - 0.2, getZ());
            return;
        }
        if (target == null || !target.isAlive()) { discard(); return; }
        Vec3d to = target.getPos().add(0, target.getHeight() / 2, 0).subtract(getPos());
        Vec3d next = to.length() > 0.8 ? getPos().add(to.normalize().multiply(0.55)) : getPos();
        setPosition(next.x, next.y, next.z);
        setYaw((float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90);
        bodyYaw = headYaw = getYaw();
        ((ServerWorld) world).spawnParticles(ParticleTypes.FLAME, next.x, next.y, next.z, 2, 0.1, 0.1, 0.1, 0.01);
        if (to.length() < 1.5 && life % 10 == 0) {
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
