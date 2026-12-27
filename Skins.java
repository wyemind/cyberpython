package cyberpython;

import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Material;
import net.minecraft.util.Identifier;
import net.minecraft.util.registry.Registry;

/** Блоки только ради своих текстур на модели змеи. */
public final class Skins {
    public static final Block BLACK = make("skin_black"), YELLOW = make("skin_yellow"),
            BLUE = make("skin_blue"), METAL = make("skin_metal"),
            VOID = make("fx_void"), RUNE = make("fx_rune"), RED = make("fx_red"), GREEN = make("fx_green"),
            SLASH = make("fx_slash"), BOOM = make("fx_boom");

    private static Block make(String name) {
        return Registry.register(Registry.BLOCK, new Identifier("cyberpython", name),
                new Block(AbstractBlock.Settings.of(Material.METAL).nonOpaque()));
    }
    public static void register() {}
}
