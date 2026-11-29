package dev.minemods.primitive;

import dev.minemods.worldlogic.api.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.SimpleTier;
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
    public static final DeferredItem<Item> BLANK=ITEMS.register("stone_workpiece",()->new Item(new Item.Properties().stacksTo(1)));
    private static final java.util.EnumMap<StoneSource,DeferredItem<Item>> BLANKS=new java.util.EnumMap<>(StoneSource.class);
    static{BLANKS.put(StoneSource.FLINT,BLANK);for(var s:StoneSource.values())if(s!=StoneSource.FLINT)BLANKS.put(s,ITEMS.register(s.blankId(),()->new Item(new Item.Properties().stacksTo(1))));}
    static Item blank(StoneSource s){return BLANKS.get(s).get();}
    static boolean isBlank(ItemStack stack){return BLANKS.values().stream().anyMatch(i->stack.is(i.get()));}
    private static final DeferredRegister<CreativeModeTab> TABS=DeferredRegister.create(net.minecraft.core.registries.Registries.CREATIVE_MODE_TAB,ID);
    private static final net.neoforged.neoforge.registries.DeferredHolder<CreativeModeTab,CreativeModeTab> TAB=TABS.register("primitive",()->CreativeModeTab.builder()
        .title(Component.translatable("itemGroup.worldlogicprimitive.primitive")).icon(()->new ItemStack(FLAKE.get()))
        .displayItems((parameters,output)->{for(var s:StoneSource.values())output.accept(blank(s));output.accept(Primitive.FLAKE.get());output.accept(Primitive.LASH.get());output.accept(Primitive.PICK.get());output.accept(Primitive.SWORD.get());output.accept(Primitive.AXE.get());output.accept(Primitive.HOE.get());output.accept(Primitive.DIG.get());}).build());
    public static final DeferredItem<Item> LASH=ITEMS.register("plant_lashing",()->new Item(new Item.Properties()));
    private static final Tier FLINT_TIER=new SimpleTier(BlockTags.INCORRECT_FOR_STONE_TOOL,48,3.0F,1.0F,5,()->Ingredient.of(FLAKE.get()));
    private static final Tier DIG_TIER=new SimpleTier(BlockTags.INCORRECT_FOR_WOODEN_TOOL,24,1.8F,0.0F,5,()->Ingredient.of(Items.STICK));
    public static final DeferredItem<PickaxeItem> PICK=ITEMS.register("flint_pickaxe",()->new PickaxeItem(FLINT_TIER,
        new Item.Properties().attributes(PickaxeItem.createAttributes(FLINT_TIER,1.0F,-2.8F))));
    public static final DeferredItem<SwordItem> SWORD=ITEMS.register("flint_sword",()->new SwordItem(FLINT_TIER,
        new Item.Properties().attributes(SwordItem.createAttributes(FLINT_TIER,3,-2.4F))));
    public static final DeferredItem<AxeItem> AXE=ITEMS.register("flint_axe",()->new AxeItem(FLINT_TIER,
        new Item.Properties().attributes(AxeItem.createAttributes(FLINT_TIER,5.0F,-3.1F))));
    public static final DeferredItem<HoeItem> HOE=ITEMS.register("flint_hoe",()->new HoeItem(FLINT_TIER,
        new Item.Properties().attributes(HoeItem.createAttributes(FLINT_TIER,-1.0F,-2.0F))));
    static Item toolItem(FractureGeometry.ToolKind kind){return switch(kind){
        case PICKAXE->PICK.get();case SWORD->SWORD.get();case AXE->AXE.get();case HOE->HOE.get();
    };}
    static java.util.Optional<FractureGeometry.ToolKind> toolKind(ItemStack stack){
        for(var kind:FractureGeometry.ToolKind.values())if(stack.is(toolItem(kind)))return java.util.Optional.of(kind);
        return java.util.Optional.empty();
    }
    public static final DeferredItem<ShovelItem> DIG=ITEMS.register("digging_stick",()->new ShovelItem(DIG_TIER,
        new Item.Properties().attributes(ShovelItem.createAttributes(DIG_TIER,1.5F,-3.0F))));
    public Primitive(IEventBus bus){
        ITEMS.register(bus);TABS.register(bus);
        bus.addListener(Primitive::setup);
        bus.addListener(FractureNetwork::register);
        NeoForge.EVENT_BUS.addListener(Primitive::rightClick);
        NeoForge.EVENT_BUS.addListener(PrimitiveQA::register);
        NeoForge.EVENT_BUS.addListener(FractureApi::tick);
        NeoForge.EVENT_BUS.addListener(Primitive::tooltip);
    }
    static ResourceLocation key(String path){return ResourceLocation.fromNamespaceAndPath(ID,path);}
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
    private static void tooltip(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent e){
        if(isBlank(e.getItemStack()))return;
        FractureData.read(e.getItemStack()).ifPresent(s->{
            var kind=toolKind(e.getItemStack()).orElse(FractureGeometry.ToolKind.PICKAXE);
            var q=FractureGeometry.evaluate(s,kind);
            var lines=e.getToolTip();
            lines.add(Component.translatable("worldlogicprimitive.tooltip.integrity",Math.round(q.integrity()*100),s.cracks().size()).withStyle(net.minecraft.ChatFormatting.GRAY));
            lines.add(Component.translatable("worldlogicprimitive.tooltip.form",Math.round(q.edge()*100),Math.round(q.balance()*100)).withStyle(net.minecraft.ChatFormatting.GRAY));
            if(toolKind(e.getItemStack()).isPresent()){
                // Native max damage is the original manufacturing result, not a recalculation after an upgrade.
                lines.add(Component.translatable("worldlogicprimitive.tooltip.durability",e.getItemStack().getMaxDamage()-e.getItemStack().getDamageValue(),e.getItemStack().getMaxDamage()).withStyle(net.minecraft.ChatFormatting.GRAY));
            }else lines.add(Component.translatable(q.usable()?"worldlogicprimitive.tooltip.ready":"worldlogicprimitive.tooltip.unready").withStyle(q.usable()?net.minecraft.ChatFormatting.GREEN:net.minecraft.ChatFormatting.GRAY));
        });
    }
    private static void setup(FMLCommonSetupEvent e){
        e.enqueueWork(()->{
            PrimitiveApi.register();
            FractureApi.register();
            for(var s:StoneSource.values())register(blank(s),s.parts(1));
            WorldLogicRecipes.registerProcessingProvider(key("hands"),PrimitiveApi::processing);
            // Reuse actual Core material IDs and source geometry; no local density/hardness table.
            register(FLAKE.get(),scaled(Items.FLINT,.60));
            register(LASH.get(),scaled(Items.STRING,1));
            register(DIG.get(),scaled(Items.STICK,.90));
            var parts=new ArrayList<>(scaled(Items.FLINT,.60));
            parts.addAll(scaled(Items.STICK,1));
            parts.addAll(scaled(Items.STRING,1));
            for(var kind:FractureGeometry.ToolKind.values())register(toolItem(kind),parts);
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
