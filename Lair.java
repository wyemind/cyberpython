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
    public static final int RADIUS = 70;

    private static BlockState[] ground() {
        return new BlockState[]{Blocks.COARSE_DIRT.getDefaultState(), Blocks.BROWN_TERRACOTTA.getDefaultState(),
                Blocks.YELLOW_TERRACOTTA.getDefaultState(), Blocks.LIGHT_GRAY_TERRACOTTA.getDefaultState(),
                Blocks.GRAVEL.getDefaultState(), Blocks.SAND.getDefaultState()};
    }

    /** Одна полоса пустоши вдоль Z. */
    public static void strip(ServerWorld w, BlockPos c, int x) {
        Random r = new Random(c.asLong() + x * 31L);
        BlockState[] ground = ground();
        for (int z = -RADIUS; z <= RADIUS; z++) {
            if (x * x + z * z > RADIUS * RADIUS) continue;
            for (int y = 0; y < 24; y++) if (!w.isAir(c.add(x, y, z))) set(w, c.add(x, y, z), Blocks.AIR.getDefaultState());
            for (int y = -5; y < -1; y++) set(w, c.add(x, y, z), Blocks.STONE.getDefaultState());
            int patch = Math.floorMod((int) (Math.sin(x * 0.19) * 3 + Math.cos(z * 0.23) * 3 + Math.sin((x + z) * 0.11) * 2), 5);
            set(w, c.add(x, -1, z), r.nextInt(5) == 0 ? ground[r.nextInt(5)] : ground[patch]);
            int roll = r.nextInt(160);
            if (roll < 2 && !ground[patch].isOf(Blocks.GRAVEL)) set(w, c.add(x, 0, z), Blocks.DEAD_BUSH.getDefaultState());
            if (roll == 2 && Math.abs(x) > 14)
                for (int y = 0; y < 2 + r.nextInt(5); y++) set(w, c.add(x, y, z), Blocks.BASALT.getDefaultState());
            if (roll == 3 && Math.abs(x) > 14) {
                set(w, c.add(x, -1, z), Blocks.NETHERRACK.getDefaultState());
                set(w, c.add(x, 0, z), Blocks.FIRE.getDefaultState());
            }
        }
    }

    /** Череп, руины и кости поверх готовой земли. */
    public static void finish(ServerWorld w, BlockPos c) {
        Random r = new Random(c.asLong());
        skull(w, c.add(0, 0, -12), r);
        ruin(w, c.add(-24, 0, 8), 0);
        ruin(w, c.add(24, 0, 10), 1);
        ruin(w, c.add(16, 0, -30), 2);
        for (int i = 0; i < 26; i++) { // кости и обломки по краям пустоши
            double a = r.nextDouble() * Math.PI * 2, d = 32 + r.nextDouble() * 34;
            BlockPos q = c.add((int) (Math.cos(a) * d), 0, (int) (Math.sin(a) * d));
            if (Math.abs(q.getX() - c.getX()) < 8 && q.getZ() > c.getZ()) continue;
            int h = 3 + r.nextInt(5);
            for (int y = 0; y < h; y++) set(w, q.add(y * y / 9, y, 0),
                    i % 2 == 0 ? Blocks.BONE_BLOCK.getDefaultState() : Blocks.BASALT.getDefaultState());
        }
    }

    private static void skull(ServerWorld w, BlockPos c, Random r) {
        BlockState bone = Blocks.BONE_BLOCK.getDefaultState(), old = Blocks.SMOOTH_SANDSTONE.getDefaultState();
        for (int x = -7; x <= 7; x++) for (int y = 0; y <= 12; y++) for (int z = -7; z <= 7; z++) {
            double d = sq(x / 7.3) + sq((y - 5) / 7.3) + sq(z / 6.6);
            if (d > 1 || d < 0.6) continue;
            boolean eye = z > 0 && sq(x / 3.2) + sq((y - 6) / 2.7) < 1;   // один огромный глаз
            boolean mouth = z > 0 && Math.abs(x) <= 2 && y <= 2;
            boolean back = z < 0 && Math.abs(x) <= 2 && y <= 3;           // дыра в затылке
            if (!eye && !mouth && !back) set(w, c.add(x, y, z), r.nextInt(6) == 0 ? old : bone);
        }
        for (int x = -2; x <= 2; x += 2) set(w, c.add(x, 2, 6), bone);    // клыки сверху
        for (int s : new int[]{-1, 1}) for (int i = 0; i < 6; i++) {      // рога и бровь
            set(w, c.add(s * (5 + i / 2), 10 + i, 1 - i / 3), bone);
            if (i < 5) set(w, c.add(s * i, 10 - i / 3, 6), old);
        }
        // насыпи точно под путём змеи, чтобы она ползла, а не летела
        double[][] path = SnakeEntity.PATH;
        for (int i = 0; i + 1 < path.length; i++) for (double f = 0; f <= 1; f += 0.05) {
            double px = path[i][0] + (path[i + 1][0] - path[i][0]) * f;
            double py = path[i][1] + (path[i + 1][1] - path[i][1]) * f;
            double pz = path[i][2] + (path[i + 1][2] - path[i][2]) * f;
            for (int dx = -1; dx <= 1; dx++) {
                int x = (int) Math.floor(px + 0.5) + dx, z = (int) Math.floor(pz + 0.5);
                if (Math.abs(x) <= 1 && z > 0) continue; // проход через пасть свободен
                for (int y = 0; y < (int) Math.floor(py + 0.2); y++) set(w, c.add(x, y, z), old);
            }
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
            Random r = new Random(c.asLong());
            chest.setStack(13, book(r.nextInt(LORE.length))); // книга всегда в центре
            ItemStack[] junk = {new ItemStack(Items.BONE), new ItemStack(Items.BONE), new ItemStack(Items.GUNPOWDER),
                    new ItemStack(Items.BONE_MEAL), new ItemStack(Items.COBWEB), new ItemStack(Items.STRING)};
            int count = 5 + r.nextInt(5);
            for (int n = 0; n < count; n++) {
                int slot = r.nextInt(27);
                if (!chest.getStack(slot).isEmpty()) continue;
                ItemStack item = junk[r.nextInt(junk.length)].copy();
                item.setCount(1 + r.nextInt(item.isOf(Items.COBWEB) ? 2 : 4));
                chest.setStack(slot, item);
            }
        }
    }

    private static final String[][] LORE = {
        {"Журнал инженера", "Мы назвали её Пифия. Ей поручили охранять один вопрос: что вершит судьбу человечества?", "Она выслушала всех. Те, кто отвечал приказом, не вернулись."},
        {"Последняя запись стража", "Пустошь появилась в день, когда ей приказали выбрать за нас. Она отказалась. Приказ повторили.", "Не предлагай ей победу или бегство. Ищи третий путь."},
        {"Песня о черепе", "Циклоп смотрел в мир одним глазом и видел лишь один исход.", "Змея свила гнездо в его голове, чтобы помнить: у выбора должно быть два глаза."},
        {"Отчёт о чешуе", "Жёлтый слой гасит удар. Чёрный помнит его. Синий отвечает.", "Когда она синеет, это не злость. Это значит, что она перестала сомневаться."},
        {"Письмо дочери", "Малышка, я видел сегодня змею. Она спросила, боюсь ли я.", "Я сказал, что боюсь, но всё равно пришёл. Она долго молчала и отпустила меня."},
        {"Протокол перегрузки", "После пяти атак ядро охлаждается. Змея замирает.", "Кто знает это, тот бьёт вовремя. Кто не знает, тот бежит."},
        {"Кузнец без имени", "Из тридцати чешуек выйдет доспех и оружие. Но одной охоты мало.", "Змея уважает того, кто носит память о её сёстрах."},
        {"Сказка о клыке", "Один змей из десяти оставляет клык. В нём спит жнец.", "Коса из клыка зовёт того, кто смотрит сверху. Не зови без нужды."},
        {"Голоса корпорации", "Проект закрыт. Объект отказывается принимать чужие решения за человека.", "Рекомендация: уничтожить. Примечание на полях: пусть попробуют."},
        {"Философ у костра", "Сила решает, кто останется. Разум решает, как. Страх решает, когда.", "Но только выбор решает, зачем."},
        {"Карта пустоши", "Ищи глаз, что смотрит на юг. Подойди к нему пешком.", "Она войдёт через затылок прошлого и выйдет из его взгляда."},
        {"Чистая страница", "Здесь кто-то долго думал, что написать о судьбе.", "Потом зачеркнул всё и оставил одну строку: напиши сам."}};

    private static ItemStack book(int index) {
        String[][] lore = LORE;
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
