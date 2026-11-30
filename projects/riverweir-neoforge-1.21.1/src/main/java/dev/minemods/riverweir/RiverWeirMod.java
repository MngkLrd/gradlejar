package dev.minemods.riverweir;

import dev.minemods.riverweir.block.WeirNetBlock;
import dev.minemods.riverweir.block.WeirPostBlock;
import dev.minemods.riverweir.blockentity.WeirPostBlockEntity;
import dev.minemods.riverweir.item.NetRollItem;
import dev.minemods.riverweir.logic.WeirTier;
import dev.minemods.riverweir.menu.WeirMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.javafmlmod.FMLJavaModLoadingContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(RiverWeirMod.ID)
public final class RiverWeirMod {
    public static final String ID = "riverweir";

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    public static final DeferredHolder<Block, WeirPostBlock> POST = BLOCKS.register("weir_post",
        () -> new WeirPostBlock(BlockBehaviour.Properties.of().strength(1.7f).sound(SoundType.WOOD).noOcclusion()));
    public static final DeferredHolder<Block, WeirNetBlock> NET = BLOCKS.register("weir_net",
        () -> new WeirNetBlock(BlockBehaviour.Properties.of().strength(0.6f).sound(SoundType.WOOL).noOcclusion()));

    public static final DeferredHolder<Item, BlockItem> POST_ITEM = ITEMS.register("weir_post",
        () -> new BlockItem(POST.get(), new Item.Properties()));
    public static final DeferredHolder<Item, NetRollItem> NET_ROLL = ITEMS.register("net_roll",
        () -> new NetRollItem(WeirTier.JUTE, new Item.Properties().stacksTo(64)));
    public static final DeferredHolder<Item, NetRollItem> BRONZE_NET_ROLL = ITEMS.register("bronze_net_roll",
        () -> new NetRollItem(WeirTier.BRONZE, new Item.Properties().stacksTo(64)));
    public static final DeferredHolder<Item, NetRollItem> IRON_NET_ROLL = ITEMS.register("iron_net_roll",
        () -> new NetRollItem(WeirTier.IRON, new Item.Properties().stacksTo(64)));
    public static final DeferredHolder<Item, Item> NET_TWINE = ITEMS.register("net_twine",
        () -> new Item(new Item.Properties().stacksTo(64)));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WeirPostBlockEntity>> POST_BE =
        BLOCK_ENTITIES.register("weir_post", () -> BlockEntityType.Builder.of(WeirPostBlockEntity::new, POST.get()).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<WeirMenu>> WEIR_MENU =
        MENUS.register("weir", () -> IMenuTypeExtension.create(WeirMenu::new));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = CREATIVE_TABS.register("main",
        () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.riverweir"))
            .icon(() -> new ItemStack(NET_ROLL.get()))
            .displayItems((parameters, output) -> {
                output.accept(POST_ITEM.get());
                output.accept(NET_TWINE.get());
                output.accept(NET_ROLL.get());
                output.accept(BRONZE_NET_ROLL.get());
                output.accept(IRON_NET_ROLL.get());
            })
            .build());

    public RiverWeirMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        CREATIVE_TABS.register(modBus);
        NeoForge.EVENT_BUS.addListener(RiverWeirCommands::register);
    }
}
