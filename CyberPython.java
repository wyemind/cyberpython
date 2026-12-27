package cyberpython;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v1.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.registry.Registry;

public class CyberPython implements ModInitializer {
    public static final Identifier ABILITY = new Identifier("cyberpython", "ability");
    public static final EntityType<SnakeEntity> SNAKE = Registry.register(Registry.ENTITY_TYPE,
            new Identifier("cyberpython", "python"),
            FabricEntityTypeBuilder.create(SpawnGroup.MONSTER, SnakeEntity::new)
                    .dimensions(EntityDimensions.fixed(2.8f, 3f)).fireImmune().trackRangeBlocks(128).build());

    public static final EntityType<DroneEntity> DRONE = Registry.register(Registry.ENTITY_TYPE,
            new Identifier("cyberpython", "drone"),
            FabricEntityTypeBuilder.create(SpawnGroup.MONSTER, DroneEntity::new)
                    .dimensions(EntityDimensions.fixed(0.9f, 0.6f)).fireImmune().build());
    public static final Item SCALE = new Item(new Item.Settings().group(ItemGroup.MISC));

    public static final EntityType<DaggerEntity> DAGGER = Registry.register(Registry.ENTITY_TYPE,
            new Identifier("cyberpython", "thrown_dagger"),
            FabricEntityTypeBuilder.create(SpawnGroup.MISC, DaggerEntity::new)
                    .dimensions(EntityDimensions.fixed(0.6f, 0.6f)).trackedUpdateRate(1).build());

    public static final EntityType<FxEntity> FX = Registry.register(Registry.ENTITY_TYPE,
            new Identifier("cyberpython", "fx"),
            FabricEntityTypeBuilder.create(SpawnGroup.MISC, FxEntity::new)
                    .dimensions(EntityDimensions.fixed(0.5f, 0.5f)).trackRangeBlocks(128).trackedUpdateRate(1).build());

    @Override
    public void onInitialize() {
        Reaper.register();
        FabricDefaultAttributeRegistry.register(FX, FxEntity.attributes());
        FabricDefaultAttributeRegistry.register(DAGGER, DaggerEntity.attributes());
        Gear.register();
        Skins.register();
        FabricDefaultAttributeRegistry.register(DRONE, DroneEntity.attributes());
        Registry.register(Registry.ITEM, new Identifier("cyberpython", "scale"), SCALE);
        FabricDefaultAttributeRegistry.register(SNAKE, SnakeEntity.attributes());
        Registry.register(Registry.ITEM, new Identifier("cyberpython", "python_egg"),
                new SpawnEggItem(SNAKE, 0xF2C200, 0x111111, new Item.Settings().group(ItemGroup.MISC)));

        LairGen.register();
        CommandRegistrationCallback.EVENT.register((dispatcher, dedicated) -> dispatcher.register(
                CommandManager.literal("snakelair").requires(src -> src.hasPermissionLevel(2))
                        .executes(c -> {
                            ServerPlayerEntity p = c.getSource().getPlayer();
                            LairGen.queue(p.getWorld(), p.getBlockPos().add(0, 0, -45));
                            return 1;
                        })
                        .then(CommandManager.literal("find").executes(c -> {
                            ServerPlayerEntity p = c.getSource().getPlayer();
                            net.minecraft.util.math.BlockPos at = LairGen.find(p.getServer().getOverworld(), p.getBlockPos());
                            p.sendMessage(new net.minecraft.text.LiteralText(at == null ? "Поблизости подходящих мест нет"
                                    : "Логово появится рядом с X " + at.getX() + " Z " + at.getZ()), false);
                            return 1;
                        }))));

        // Ответы в диалоге: клик по строке в чате выполняет эту команду
        CommandRegistrationCallback.EVENT.register((dispatcher, dedicated) -> dispatcher.register(
                CommandManager.literal("snakesay")
                        .then(CommandManager.argument("snake", IntegerArgumentType.integer())
                        .then(CommandManager.argument("step", IntegerArgumentType.integer())
                        .then(CommandManager.argument("answer", IntegerArgumentType.integer(0, 4))
                        .executes(c -> {
                            ServerPlayerEntity p = c.getSource().getPlayer();
                            if (p.world.getEntityById(IntegerArgumentType.getInteger(c, "snake")) instanceof SnakeEntity s) {
                                s.answer(p, IntegerArgumentType.getInteger(c, "step"),
                                        IntegerArgumentType.getInteger(c, "answer"));
                            }
                            return 1;
                        }))))));

        ServerPlayNetworking.registerGlobalReceiver(ABILITY, (server, player, handler, buf, sender) -> {
            int id = buf.readInt();
            server.execute(() -> {
                if (id >= 20) Reaper.key(player, id);
                else if (id == 12 && player.getVehicle() instanceof SnakeEntity s) s.riderAbility(player, id);
                else if (id >= 10) Gear.key(player, id);
                else if (player.getVehicle() instanceof SnakeEntity s) s.riderAbility(player, id);
            });
        });
    }
}
