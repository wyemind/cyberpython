package cyberpython;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3f;
import net.minecraft.world.World;

/** Брошенный кинжал: летит вперёд и сам возвращается. */
public class DaggerEntity extends MobEntity {
    private static final TrackedData<Boolean> LEFT = DataTracker.registerData(DaggerEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private final Set<Entity> struck = new HashSet<>();
    private PlayerEntity owner;
    private Vec3d dir = Vec3d.ZERO;
    private int life;

    public DaggerEntity(EntityType<? extends MobEntity> type, World world) {
        super(type, world);
        noClip = true;
        setNoGravity(true);
    }
    public static DefaultAttributeContainer.Builder attributes() { return MobEntity.createMobAttributes(); }

    @Override protected void initDataTracker() {
        super.initDataTracker();
        dataTracker.startTracking(LEFT, false);
    }
    public boolean left() { return dataTracker.get(LEFT); }

    public void launch(PlayerEntity owner, boolean left) {
        this.owner = owner;
        dataTracker.set(LEFT, left);
        Vec3d look = owner.getRotationVector();
        Vec3d side = new Vec3d(-look.z, 0, look.x).normalize().multiply(left ? -0.7 : 0.7);
        dir = look.multiply(1.3).add(side.multiply(0.12));
        Vec3d from = owner.getEyePos().add(side).add(0, -0.3, 0);
        refreshPositionAndAngles(from.x, from.y, from.z, owner.getYaw(), 0);
    }

    @Override public void tick() {
        super.tick();
        if (world.isClient) return;
        if (owner == null || !owner.isAlive() || owner.world != world || ++life > 80) { discard(); return; }
        Vec3d pos = getPos(), next;
        if (life <= 16) next = pos.add(dir);
        else {
            if (life == 17) struck.clear(); // на обратном пути бьёт ещё раз
            Vec3d back = owner.getPos().add(0, 1, 0).subtract(pos);
            if (back.length() < 1.6) {
                playSound(SoundEvents.ITEM_ARMOR_EQUIP_NETHERITE, 1, 1.6f);
                discard();
                return;
            }
            next = pos.add(back.normalize().multiply(Math.min(1.6, 0.6 + (life - 16) * 0.1)));
        }
        setPosition(next.x, next.y, next.z);
        ServerWorld w = (ServerWorld) world;
        DustParticleEffect trail = new DustParticleEffect(
                left() ? new Vec3f(0.15f, 0.5f, 1f) : new Vec3f(1f, 0.8f, 0.1f), 1.3f);
        for (double t = 0; t < 1; t += 0.2) {
            Vec3d q = pos.lengthSquared() > 0 ? pos.add(next.subtract(pos).multiply(t)) : next;
            w.spawnParticles(trail, q.x, q.y, q.z, 1, 0.05, 0.05, 0.05, 0);
        }
        w.spawnParticles(left() ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME,
                next.x, next.y, next.z, 2, 0.15, 0.15, 0.15, 0.01);
        if (life % 4 == 0) playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.7f, 1.8f);
        for (LivingEntity e : Gear.targets(owner, getBoundingBox().expand(1.0))) {
            if (!struck.add(e)) continue;
            e.timeUntilRegen = 0;
            e.damage(DamageSource.player(owner), 22);
            if (left()) Gear.poison(e); else e.setOnFireFor(5);
            w.spawnParticles(ParticleTypes.CRIT, e.getX(), e.getBodyY(0.5), e.getZ(), 20, 0.4, 0.4, 0.4, 0.2);
        }
    }

    @Override public boolean damage(DamageSource source, float amount) { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean collides() { return false; }
    @Override public boolean shouldSave() { return false; }
}
