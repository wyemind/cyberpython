package cyberpython;

import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.registry.RegistryEntry;
import net.minecraft.world.Heightmap;
import net.minecraft.world.PersistentState;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.chunk.Chunk;

/** Редкие логова в обычном мире: на ровных равнинах, в пустынях и саваннах. */
public final class LairGen {
    private static final int CELL = 768, TRIES = 6; // квадрат мира и число мест-кандидатов в нём

    private static class Job { ServerWorld world; BlockPos center; int x = -Lair.RADIUS; }
    private static final Deque<Job> JOBS = new ArrayDeque<>();

    public static class State extends PersistentState {
        final Set<String> done = new HashSet<>();
        static State read(NbtCompound nbt) {
            State s = new State();
            s.done.addAll(nbt.getCompound("Done").getKeys());
            return s;
        }
        @Override public NbtCompound writeNbt(NbtCompound nbt) {
            NbtCompound list = new NbtCompound();
            for (String k : done) list.putBoolean(k, true);
            nbt.put("Done", list);
            return nbt;
        }
    }
    private static State state(ServerWorld w) {
        return w.getPersistentStateManager().getOrCreate(State::read, State::new, "cyberpython_lairs");
    }

    public static void queue(ServerWorld w, BlockPos center) {
        Job job = new Job();
        job.world = w;
        job.center = center;
        JOBS.add(job);
    }

    public static void register() {
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> JOBS.clear());
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Job job = JOBS.peek();
            if (job != null) { // строим по частям, чтобы игра не зависала
                for (int i = 0; i < 3 && job.x <= Lair.RADIUS; i++) Lair.strip(job.world, job.center, job.x++);
                if (job.x > Lair.RADIUS) {
                    JOBS.poll();
                    Lair.finish(job.world, job.center);
                    SnakeEntity snake = CyberPython.SNAKE.create(job.world);
                    snake.setLair(job.center.add(0, 0, -12));
                    job.world.spawnEntity(snake);
                }
            } else if (server.getTicks() % 100 == 0) {
                ServerWorld w = server.getOverworld();
                for (ServerPlayerEntity p : w.getPlayers()) if (check(w, p.getBlockPos())) break;
            }
        });
    }

    private static List<BlockPos> candidates(ServerWorld w, int cx, int cz) {
        Random r = new Random(w.getSeed() ^ (cx * 341873128712L + cz * 132897987541L));
        List<BlockPos> out = new ArrayList<>();
        for (int i = 0; i < TRIES; i++)
            out.add(new BlockPos(cx * CELL + 100 + r.nextInt(CELL - 200), 64, cz * CELL + 100 + r.nextInt(CELL - 200)));
        return out;
    }
    private static boolean biomeFits(ServerWorld w, BlockPos p) {
        RegistryEntry<Biome> b = w.getBiome(p);
        return b.matchesKey(BiomeKeys.PLAINS) || b.matchesKey(BiomeKeys.SUNFLOWER_PLAINS) || b.matchesKey(BiomeKeys.DESERT)
                || b.matchesKey(BiomeKeys.SAVANNA) || b.matchesKey(BiomeKeys.SAVANNA_PLATEAU);
    }

    /** Высота земли, если место ровное, сухое и необжитое; иначе null. */
    private static Integer flatGround(ServerWorld w, BlockPos c) {
        List<Integer> heights = new ArrayList<>();
        for (int dx = -40; dx <= 40; dx += 20) for (int dz = -40; dz <= 40; dz += 20) {
            int x = c.getX() + dx, z = c.getZ() + dz;
            Chunk chunk = w.getChunk(x >> 4, z >> 4);
            if (chunk.getInhabitedTime() > 200) return null; // здесь уже кто-то жил: не сносим
            int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (w.getBlockState(new BlockPos(x, y - 1, z)).isOf(Blocks.WATER)) return null;
            heights.add(y);
        }
        Collections.sort(heights);
        return heights.get(21) - heights.get(3) <= 7 ? heights.get(12) : null;
    }

    private static boolean check(ServerWorld w, BlockPos player) {
        State state = state(w);
        int cx = Math.floorDiv(player.getX(), CELL), cz = Math.floorDiv(player.getZ(), CELL);
        if (state.done.contains(cx + "," + cz)) return false;
        int index = 0;
        for (BlockPos c : candidates(w, cx, cz)) {
            String key = cx + "," + cz + "," + index++;
            if (state.done.contains(key) || Math.hypot(c.getX() - player.getX(), c.getZ() - player.getZ()) > 150) continue;
            Integer y = biomeFits(w, c) ? flatGround(w, c) : null;
            state.done.add(key);
            state.markDirty();
            if (y == null) continue;
            state.done.add(cx + "," + cz);
            queue(w, new BlockPos(c.getX(), y, c.getZ()));
            return true;
        }
        return false;
    }

    /** Для проверки: ближайшее подходящее место, где логово ещё не появлялось. */
    public static BlockPos find(ServerWorld w, BlockPos from) {
        State state = state(w);
        List<BlockPos> all = new ArrayList<>();
        int cx = Math.floorDiv(from.getX(), CELL), cz = Math.floorDiv(from.getZ(), CELL);
        for (int i = -3; i <= 3; i++) for (int k = -3; k <= 3; k++) {
            if (state.done.contains((cx + i) + "," + (cz + k))) continue;
            List<BlockPos> list = candidates(w, cx + i, cz + k);
            for (int n = 0; n < list.size(); n++)
                if (!state.done.contains((cx + i) + "," + (cz + k) + "," + n) && biomeFits(w, list.get(n))) all.add(list.get(n));
        }
        all.sort(Comparator.comparingDouble(p -> p.getSquaredDistance(from)));
        for (int i = 0; i < Math.min(8, all.size()); i++) if (flatGround(w, all.get(i)) != null) return all.get(i);
        return null;
    }
}
