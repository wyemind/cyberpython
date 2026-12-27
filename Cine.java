package cyberpython;

import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

/** Запуск кинокамеры на клиенте. */
public final class Cine {
    public static final Identifier ID = new Identifier("cyberpython", "cine");
    public static final int INTRO = 1, ULT = 2, EMERGE = 3, SHIFT = 4;

    public static void play(ServerPlayerEntity p, int shot, Entity subject, Entity target, int ticks) {
        var buf = PacketByteBufs.create();
        buf.writeInt(shot);
        buf.writeInt(subject.getId());
        buf.writeInt(target == null ? -1 : target.getId());
        buf.writeInt(ticks);
        ServerPlayNetworking.send(p, ID, buf);
    }
}
