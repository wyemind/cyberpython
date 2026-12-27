package cyberpython;

import java.util.*;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

/** Кто уже приручил змею: одна на игрока, сохраняется в мире. */
public class TamedState extends PersistentState {
    private final Set<UUID> owners = new HashSet<>();

    private static TamedState get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager()
                .getOrCreate(TamedState::read, TamedState::new, "cyberpython_tamed");
    }
    private static TamedState read(NbtCompound nbt) {
        TamedState s = new TamedState();
        NbtCompound list = nbt.getCompound("Owners");
        for (String key : list.getKeys()) s.owners.add(UUID.fromString(key));
        return s;
    }
    @Override public NbtCompound writeNbt(NbtCompound nbt) {
        NbtCompound list = new NbtCompound();
        for (UUID id : owners) list.putBoolean(id.toString(), true);
        nbt.put("Owners", list);
        return nbt;
    }
    public static boolean has(MinecraftServer s, UUID id) { return get(s).owners.contains(id); }
    public static void set(MinecraftServer s, UUID id, boolean tamed) {
        TamedState state = get(s);
        if (tamed) state.owners.add(id); else state.owners.remove(id);
        state.markDirty();
    }
}
