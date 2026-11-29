package dev.minemods.primitive;

import dev.minemods.worldlogic.api.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredItem;
import net.minecraft.server.level.ServerPlayer;
import java.util.ArrayList;
import java.util.List;

@Mod(Primitive.ID)
public final class Primitive {
    public static final String ID="worldlogicprimitive";
    private static final DeferredRegister.Items ITEMS=DeferredRegister.createItems(ID);
    public static final DeferredItem<Item> FLAKE=ITEMS.register("flint_flake",()->new Item(new Item.Properties().durability(16)));
    public static final DeferredItem<Item> LASH=ITEMS.register("plant_lashing",()->new Item(new Item.Properties()));
    public static final DeferredItem<PickaxeItem> PICK=ITEMS.register("flint_pickaxe",()->new PickaxeItem(Tiers.STONE,
        new Item.Properties().durability(48).attributes(PickaxeItem.createAttributes(Tiers.STONE,1.0F,-2.8F))));
    public static final DeferredItem<ShovelItem> DIG=ITEMS.register("digging_stick",()->new ShovelItem(Tiers.WOOD,
        new Item.Properties().durability(24).attributes(ShovelItem.createAttributes(Tiers.WOOD,1.5F,-3.0F))));
    public Primitive(IEventBus bus){
        ITEMS.register(bus);
        bus.addListener(Primitive::setup);
        bus.addListener(Primitive::creative);
        NeoForge.EVENT_BUS.addListener(Primitive::rightClick);
        NeoForge.EVENT_BUS.addListener(PrimitiveQA::register);
    }
    static ResourceLocation key(String path){return ResourceLocation.fromNamespaceAndPath(ID,path);}
    private static void creative(BuildCreativeModeTabContentsEvent event){
        if(event.getTabKey().equals(CreativeModeTabs.TOOLS_AND_UTILITIES)){event.accept(FLAKE.get());event.accept(LASH.get());event.accept(PICK.get());event.accept(DIG.get());}
    }
    private static void rightClick(PlayerInteractEvent.RightClickItem e){
        if(e.getHand()!=InteractionHand.MAIN_HAND||!e.getEntity().isShiftKeyDown()||e.getEntity().isCreative()||e.getEntity().isSpectator())return;
        if(PrimitiveApi.preview(e.getEntity().getMainHandItem(),e.getEntity().getOffhandItem()).isEmpty())return;
        // Do not cancel the client event: the vanilla use-item packet must reach the server.
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        var result=PrimitiveApi.perform(p);
        if(result==PrimitiveApi.Outcome.APPLIED)p.displayClientMessage(Component.translatable("worldlogicprimitive.action.done"),true);
        // Consume only the server-side interaction, including a cooldown rejection.
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
    }
    private static void setup(FMLCommonSetupEvent e){
        e.enqueueWork(()->{
            PrimitiveApi.register();
            WorldLogicRecipes.registerProcessingProvider(key("hands"),PrimitiveApi::processing);
            // Reuse actual Core material IDs and source geometry; no local density/hardness table.
            register(FLAKE.get(),scaled(Items.FLINT,.60));
            register(LASH.get(),scaled(Items.STRING,1));
            register(DIG.get(),scaled(Items.STICK,.90));
            var parts=new ArrayList<>(scaled(Items.FLINT,.60));
            parts.addAll(scaled(Items.STICK,1));
            parts.addAll(scaled(Items.STRING,1));
            register(PICK.get(),parts);
        });
    }
    private static List<PhysicalMaterials.Component> scaled(Item item,double factor){
        var profile=PhysicalMaterials.item(new ItemStack(item));
        if(profile.evidence()==PhysicalMaterials.Evidence.UNKNOWN)return List.of();
        return profile.components().stream().map(c->new PhysicalMaterials.Component(c.materialId(),c.volumeM3()*factor)).toList();
    }
    private static void register(Item item,List<PhysicalMaterials.Component> parts){
        if(!parts.isEmpty())PhysicalMaterials.registerObject(PhysicalMaterials.Domain.ITEM,BuiltInRegistries.ITEM.getKey(item),parts);
    }
}
