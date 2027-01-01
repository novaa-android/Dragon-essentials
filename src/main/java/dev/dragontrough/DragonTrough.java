package dev.dragontrough;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(DragonTrough.ID)
public class DragonTrough {
    public static final String ID = "dragontrough";

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    public static final DeferredItem<Item> LEASH = ITEMS.registerSimpleItem("dragon_leash");
    public static final DeferredItem<Item> TREAT = ITEMS.registerSimpleItem("dragon_treat");
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);

    public static final DeferredBlock<TroughBlock> TROUGH = BLOCKS.register("feeding_trough",
            () -> new TroughBlock(BlockBehaviour.Properties.of()
                    .strength(2.0F).sound(SoundType.WOOD).noOcclusion()));
    public static final DeferredItem<BlockItem> TROUGH_ITEM = ITEMS.registerSimpleBlockItem(TROUGH);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TroughBlockEntity>> TROUGH_ENTITY =
            BLOCK_ENTITIES.register("feeding_trough",
                    () -> BlockEntityType.Builder.of(TroughBlockEntity::new, TROUGH.get()).build(null));

    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    public static final DeferredHolder<MenuType<?>, MenuType<TroughMenu>> TROUGH_MENU =
            MENUS.register("feeding_trough", () -> new MenuType<>(TroughMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final ModConfigSpec CONFIG;
    public static final ModConfigSpec.IntValue FEED_INTERVAL;
    public static final ModConfigSpec.IntValue RADIUS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        FEED_INTERVAL = b.comment("Seconds between bites while a dragon is hungry")
                .defineInRange("secondsBetweenBites", 5, 2, 60);
        RADIUS = b.comment("How far (in blocks) a dragon can be from the trough")
                .defineInRange("radius", 20, 2, 32);
        CONFIG = b.build();
    }

    public DragonTrough(IEventBus bus, ModContainer container) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        MENUS.register(bus);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            TroughClient.register(bus);
        }
        bus.addListener(this::addToCreativeTab);
        DragonLeash.register();
        DragonTreat.register();
        container.registerConfig(ModConfig.Type.COMMON, CONFIG);
    }

    private void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(TROUGH_ITEM.get());
        }
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(LEASH.get());
            event.accept(TREAT.get());
        }
    }
}
