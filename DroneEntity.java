package cyberpython;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Тесла-дрон: летает вокруг игрока, бьёт током, его можно сбить. */
public class DroneEntity extends HostileEntity {
    private SnakeEntity boss;
    private int slot, life;

    public DroneEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
        setNoGravity(true);
    }
    public static DefaultAttributeContainer.Builder attributes() {
        return HostileEntity.createHostileAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH, 20);
    }
    public void init(SnakeEntity boss, int slot) { this.boss = boss; this.slot = slot; }

    @Override protected void mobTick() {
        if (boss == null || !boss.isAlive() || ++life > 240) { discard(); return; }
        LivingEntity p = null;
        if (boss.state() == SnakeEntity.TAMED) {
            for (net.minecraft.entity.mob.HostileEntity e : world.getEntitiesByClass(net.minecraft.entity.mob.HostileEntity.class,
                    getBoundingBox().expand(24), x -> x.isAlive() && !(x instanceof DroneEntity) && x != boss))
                if (p == null || distanceTo(e) < distanceTo(p)) p = e;
            if (p == null) p = boss;
        } else {
            PlayerEntity player = world.getClosestPlayer(this, 48);
            if (player != null && !player.isCreative() && !player.isSpectator()) p = player;
        }
        if (p == null) return;
        double a = life * 0.07 + slot * Math.PI / 2;
        Vec3d goal = p.getPos().add(Math.cos(a) * 4, 2.5, Math.sin(a) * 4);
        setVelocity(goal.subtract(getPos()).multiply(0.15));
        if (life % 40 == slot * 10 && p != boss) {
            Vec3d from = getPos(), d = p.getPos().add(0, 1, 0).subtract(from);
            for (double t = 0; t < 1; t += 0.08) {
                Vec3d q = from.add(d.multiply(t));
                ((ServerWorld) world).spawnParticles(ParticleTypes.ELECTRIC_SPARK, q.x, q.y, q.z, 2, 0.1, 0.1, 0.1, 0);
            }
            playSound(SoundEvents.BLOCK_BEACON_DEACTIVATE, 1, 2);
            p.damage(DamageSource.mob(this), 4);
        }
    }
    @Override public boolean shouldSave() { return false; }
}
