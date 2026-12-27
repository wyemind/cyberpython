package cyberpython;

import java.util.Random;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.LiteralText;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

/** Логово: выжженная пустошь, череп циклопа, руины с книгами. Фасад черепа смотрит на +Z. */
public final class Lair {
    public static void build(ServerWorld w, BlockPos c) {
        Random r = new Random(c.asLong());
        BlockState[] ground = {Blocks.COARSE_DIRT.getDefaultState(), Blocks.BROWN_TERRACOTTA.getDefaultState(),
                Blocks.YELLOW_TERRACOTTA.getDefaultState(), Blocks.LIGHT_GRAY_TERRACOTTA.getDefaultState(),
                Blocks.GRAVEL.getDefaultState(), Blocks.SAND.getDefaultState()};
        for (int x = -40; x <= 40; x++) for (int z = -40; z <= 40; z++) {
            if (x * x + z * z > 1600) continue;
            for (int y = 0; y < 24; y++) set(w, c.add(x, y, z), Blocks.AIR.getDefaultState());
            for (int y = -4; y < -1; y++) set(w, c.add(x, y, z), Blocks.STONE.getDefaultState());
            // крупные пятна жёлтого, серого и коричневого
            int patch = Math.floorMod((int) (Math.sin(x * 0.19) * 3 + Math.cos(z * 0.23) * 3 + Math.sin((x + z) * 0.11) * 2), 5);
            set(w, c.add(x, -1, z), r.nextInt(5) == 0 ? ground[r.nextInt(5)] : ground[patch]);
            int roll = r.nextInt(160);
            if (roll < 2) set(w, c.add(x, 0, z), Blocks.DEAD_BUSH.getDefaultState());
            if (roll == 2 && Math.abs(x) > 14) { // обугленные стволы
                for (int y = 0; y < 2 + r.nextInt(5); y++) set(w, c.add(x, y, z), Blocks.BASALT.getDefaultState());
            }
            if (roll == 3 && Math.abs(x) > 14) {
                set(w, c.add(x, -1, z), Blocks.NETHERRACK.getDefaultState());
                set(w, c.add(x, 0, z), Blocks.FIRE.getDefaultState());
            }
        }
        skull(w, c.add(0, 0, -12), r);
        ruin(w, c.add(-24, 0, 8), 0);
        ruin(w, c.add(24, 0, 10), 1);
        ruin(w, c.add(16, 0, -26), 2);
    }

    private static void skull(ServerWorld w, BlockPos c, Random r) {
        BlockState bone = Blocks.BONE_BLOCK.getDefaultState(), old = Blocks.SMOOTH_SANDSTONE.getDefaultState();
        for (int x = -12; x <= 12; x++) for (int y = 0; y <= 20; y++) for (int z = -12; z <= 12; z++) {
            double d = sq(x / 11.0) + sq((y - 9) / 11.0) + sq(z / 10.0);
            if (d > 1 || d < 0.68) continue;
            boolean eye = z > 0 && sq(x / 5.0) + sq((y - 12) / 4.5) < 1;   // один огромный глаз
            boolean mouth = z > 0 && Math.abs(x) <= 5 && y >= 0 && y <= 5;
            boolean back = z < 0 && sq(x / 4.0) + sq((y - 4) / 4.5) < 1;   // дыра в затылке
            if (!eye && !mouth && !back) set(w, c.add(x, y, z), r.nextInt(6) == 0 ? old : bone);
        }
        for (int x = -5; x <= 5; x += 2) { // зубы
            for (int y = 0; y < 2; y++) set(w, c.add(x, y, 9), bone);
            set(w, c.add(x, 5, 9), bone);
        }
        for (int s : new int[]{-1, 1}) for (int i = 0; i < 9; i++) { // рога и бровь
            set(w, c.add(s * (8 + i / 2), 15 + i, 2 - i / 3), bone);
            if (i < 7) set(w, c.add(s * i, 17 - i / 4, 9), old);
        }
    }
    private static double sq(double v) { return v * v; }

    private static void ruin(ServerWorld w, BlockPos c, int index) {
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
            set(w, c.add(x, -1, z), Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState());
            if (Math.abs(x) == 3 || Math.abs(z) == 3) {
                int h = Math.floorMod(x * 7 + z * 3, 4);
                if (z != 3 || Math.abs(x) > 1) for (int y = 0; y < h; y++)
                    set(w, c.add(x, y, z), Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.getDefaultState());
            }
        }
        for (int s : new int[]{-3, 3}) {
            for (int y = 0; y < 4; y++) set(w, c.add(s, y, -3), Blocks.POLISHED_BASALT.getDefaultState());
            set(w, c.add(s, 4, -3), Blocks.SOUL_LANTERN.getDefaultState());
        }
        set(w, c, Blocks.CHEST.getDefaultState());
        if (w.getBlockEntity(c) instanceof ChestBlockEntity chest) {
            chest.setStack(4, book(index));
            chest.setStack(12, new ItemStack(Items.GOLDEN_APPLE, 3));
            chest.setStack(14, new ItemStack(Items.FIREWORK_ROCKET, 16));
            chest.setStack(22, new ItemStack(CyberPython.SCALE, 2));
        }
    }

    private static ItemStack book(int index) {
        String[][] lore = {
            {"Журнал инженера", "Мы назвали её Пифия. Ей поручили охранять один вопрос: что вершит судьбу человечества?",
             "Сила, разум, судьба, страх... Она выслушала всех. Те, кто отвечал приказом, не вернулись."},
            {"Последняя запись стража", "Пустошь появилась в день, когда ей приказали выбрать за нас. Она отказалась. Приказ повторили.",
             "Мой совет пришедшему: не предлагай ей победу или бегство. Ищи третий путь."},
            {"Песня о черепе", "Циклоп смотрел в мир одним глазом и видел лишь один исход.",
             "Змея свила гнездо в его голове, чтобы помнить: у всякого выбора должно быть два глаза."}};
        ItemStack stack = new ItemStack(Items.WRITTEN_BOOK);
        NbtList pages = new NbtList();
        for (int i = 1; i < lore[index].length; i++)
            pages.add(NbtString.of(Text.Serializer.toJson(new LiteralText(lore[index][i]))));
        stack.getOrCreateNbt().putString("title", lore[index][0]);
        stack.getOrCreateNbt().putString("author", "Пустошь");
        stack.getOrCreateNbt().put("pages", pages);
        return stack;
    }

    private static void set(ServerWorld w, BlockPos p, BlockState s) { w.setBlockState(p, s, 2); }
}
