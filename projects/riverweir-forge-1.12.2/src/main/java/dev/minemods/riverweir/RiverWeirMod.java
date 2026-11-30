package dev.minemods.riverweir;

import dev.minemods.riverweir.block.WeirNetBlock;
import dev.minemods.riverweir.block.WeirPostBlock;
import dev.minemods.riverweir.blockentity.WeirPostTileEntity;
import dev.minemods.riverweir.command.CommandRiverWeirQA;
import dev.minemods.riverweir.item.NetRollItem;
import dev.minemods.riverweir.logic.WeirTier;
import dev.minemods.riverweir.menu.GuiHandler;
import dev.minemods.riverweir.proxy.CommonProxy;
import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;
import net.minecraftforge.fml.common.network.NetworkRegistry;

@Mod(
    modid = RiverWeirMod.ID,
    name = RiverWeirMod.NAME,
    version = RiverWeirMod.VERSION,
    acceptedMinecraftVersions = "[1.12.2]",
    dependencies = "required-after:forge@[14.23.5.2859,);required-after:tfc@[1.7.23.181,)"
)
public final class RiverWeirMod {
    public static final String ID = "riverweir";
    public static final String NAME = "River Weir";
    public static final String VERSION = "0.4.4";

    @Mod.Instance(ID)
    public static RiverWeirMod INSTANCE;

    @SidedProxy(clientSide = "dev.minemods.riverweir.proxy.ClientProxy", serverSide = "dev.minemods.riverweir.proxy.CommonProxy")
    public static CommonProxy PROXY;

    public static final CreativeTabs TAB = new CreativeTabs(ID) {
        @Override public ItemStack createIcon() { return new ItemStack(NET_ROLL); }
    };

    public static final WeirPostBlock POST = (WeirPostBlock)new WeirPostBlock()
        .setRegistryName(ID, "weir_post").setUnlocalizedName(ID + ".weir_post").setCreativeTab(TAB);

    public static final WeirNetBlock NET_JUTE = createNet("weir_net_jute", WeirTier.JUTE, false);
    public static final WeirNetBlock NET_BRONZE = createNet("weir_net_bronze", WeirTier.BRONZE, false);
    public static final WeirNetBlock NET_IRON = createNet("weir_net_iron", WeirTier.IRON, false);
    public static final WeirNetBlock NET_JUTE_CAUGHT = createNet("weir_net_jute_caught", WeirTier.JUTE, true);
    public static final WeirNetBlock NET_BRONZE_CAUGHT = createNet("weir_net_bronze_caught", WeirTier.BRONZE, true);
    public static final WeirNetBlock NET_IRON_CAUGHT = createNet("weir_net_iron_caught", WeirTier.IRON, true);

    public static final ItemBlock POST_ITEM = (ItemBlock)new ItemBlock(POST)
        .setRegistryName(POST.getRegistryName()).setUnlocalizedName(ID + ".weir_post");
    public static final NetRollItem NET_ROLL = new NetRollItem(WeirTier.JUTE, "net_roll");
    public static final NetRollItem BRONZE_NET_ROLL = new NetRollItem(WeirTier.BRONZE, "bronze_net_roll");
    public static final NetRollItem IRON_NET_ROLL = new NetRollItem(WeirTier.IRON, "iron_net_roll");
    public static final Item NET_TWINE = new Item().setRegistryName(ID, "net_twine")
        .setUnlocalizedName(ID + ".net_twine").setCreativeTab(TAB);

    private static WeirNetBlock createNet(String name, WeirTier tier, boolean caught) {
        WeirNetBlock block = new WeirNetBlock(tier, caught);
        block.setRegistryName(ID, name);
        block.setUnlocalizedName(ID + "." + name);
        return block;
    }

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        GameRegistry.registerTileEntity(WeirPostTileEntity.class, new ResourceLocation(ID, "weir_post"));
        NetworkRegistry.INSTANCE.registerGuiHandler(this, new GuiHandler());
        PROXY.preInit();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        PROXY.init();
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(new CommandRiverWeirQA());
    }

    @Mod.EventBusSubscriber(modid = ID)
    public static final class RegistryEvents {
        private RegistryEvents() {}

        @SubscribeEvent
        public static void registerBlocks(RegistryEvent.Register<Block> event) {
            event.getRegistry().registerAll(POST, NET_JUTE, NET_BRONZE, NET_IRON,
                NET_JUTE_CAUGHT, NET_BRONZE_CAUGHT, NET_IRON_CAUGHT);
        }

        @SubscribeEvent
        public static void registerItems(RegistryEvent.Register<Item> event) {
            event.getRegistry().registerAll(POST_ITEM, NET_TWINE, NET_ROLL, BRONZE_NET_ROLL, IRON_NET_ROLL);
        }
    }
}
