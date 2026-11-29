package dev.minemods.primitive;

import dev.minemods.worldlogic.api.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import java.util.*;

public final class PrimitiveApi {
    public static final int API_VERSION=1,API_REVISION=0;
    public static final WorldLogicCapabilities.Key<Contract> KEY=new WorldLogicCapabilities.Key<>(Primitive.key("hand_processing"),API_VERSION,Contract.class);
    private static final TagKey<Item> HAMMERS=TagKey.create(Registries.ITEM,Primitive.key("knapping_hammers"));
    private static final TagKey<Item> FIBROUS=TagKey.create(Registries.ITEM,Primitive.key("lashing_sources"));
    public enum Action { KNAP, CARVE, STRIP }
    public enum Outcome { APPLIED, NO_RECIPE, INVALID_PLAYER, COOLDOWN }
    public record Plan(Action action,int mainConsumed,int supportWear,ItemStack output){
        public Plan{output=output.copy();}
        @Override public ItemStack output(){return output.copy();}
    }
    public interface Contract{
        Optional<Plan> preview(ItemStack main,ItemStack support);
        Outcome perform(ServerPlayer player);
    }
    private static final Contract CONTRACT=new Contract(){
        public Optional<Plan> preview(ItemStack a,ItemStack b){return PrimitiveApi.preview(a,b);}
        public Outcome perform(ServerPlayer p){return PrimitiveApi.perform(p);}
    };
    private PrimitiveApi(){}
    static void register(){WorldLogicCapabilities.register(KEY,API_REVISION,Primitive.ID,CONTRACT);}
    /** Pure query: no inventory, fatigue or world mutation. */
    public static Optional<Plan> preview(ItemStack main,ItemStack support){
        if(main.isEmpty()||support.isEmpty())return Optional.empty();
        if(main.is(Items.FLINT)&&support.is(HAMMERS))
            return Optional.of(new Plan(Action.KNAP,1,0,new ItemStack(Primitive.FLAKE.get())));
        if(support.is(Primitive.FLAKE.get())){
            if(main.is(Items.STICK))return Optional.of(new Plan(Action.CARVE,1,1,new ItemStack(Primitive.DIG.get())));
            if(main.is(FIBROUS))return Optional.of(new Plan(Action.STRIP,1,1,new ItemStack(Primitive.LASH.get())));
        }
        return Optional.empty();
    }
    /** Server-thread transaction using current held stacks only; no arbitrary remote inventory or block access. */
    public static Outcome perform(ServerPlayer p){
        if(p==null||!p.serverLevel().getServer().isSameThread()||!p.isAlive()||p.isCreative()||p.isSpectator()||!p.isShiftKeyDown())
            return Outcome.INVALID_PLAYER;
        var main=p.getMainHandItem();var support=p.getOffhandItem();
        var plan=preview(main,support);
        if(plan.isEmpty())return Outcome.NO_RECIPE;
        if(p.getCooldowns().isOnCooldown(main.getItem())||p.getCooldowns().isOnCooldown(Primitive.FLAKE.get()))return Outcome.COOLDOWN;
        var recipe=plan.get();
        var out=recipe.output();
        Item input=main.getItem();
        main.shrink(recipe.mainConsumed());
        if(recipe.supportWear()>0)support.hurtAndBreak(recipe.supportWear(),p,EquipmentSlot.OFFHAND);
        p.getCooldowns().addCooldown(input,8);
        // Shared cooldown across all three hand processes, independent of switching input items.
        p.getCooldowns().addCooldown(Primitive.FLAKE.get(),8);
        p.getInventory().add(out);
        if(!out.isEmpty())p.drop(out,false);
        WorldLogicApi.addExertion(p,.2);
        p.swing(InteractionHand.MAIN_HAND,true);
        p.serverLevel().playSound(null,p.blockPosition(),recipe.action()==Action.KNAP?SoundEvents.STONE_HIT:SoundEvents.WOOD_HIT,SoundSource.PLAYERS,.6F,1.1F);
        return Outcome.APPLIED;
    }
    static List<WorldLogicRecipes.ProcessingRecipe> processing(){
        return List.of(
            descriptor("knap",List.of(new ItemStack(Items.FLINT)),java.util.Arrays.stream(StoneSource.values()).map(s->new ItemStack(s.input())).filter(s->!s.isEmpty()).toList(),WorldLogicRecipes.Role.SUPPORT,new ItemStack(Primitive.FLAKE.get())),
            descriptor("carve",List.of(new ItemStack(Items.STICK)),List.of(new ItemStack(Primitive.FLAKE.get())),WorldLogicRecipes.Role.TOOL,new ItemStack(Primitive.DIG.get())),
            descriptor("strip",List.of(new ItemStack(Items.SUGAR_CANE),new ItemStack(Items.VINE)),List.of(new ItemStack(Primitive.FLAKE.get())),WorldLogicRecipes.Role.TOOL,new ItemStack(Primitive.LASH.get())));
    }
    private static WorldLogicRecipes.ProcessingRecipe descriptor(String id,List<ItemStack> main,List<ItemStack> support,WorldLogicRecipes.Role role,ItemStack output){
        return new WorldLogicRecipes.ProcessingRecipe(Primitive.key(id),"worldlogicprimitive.processing."+id,List.of(
            new WorldLogicRecipes.Slot(WorldLogicRecipes.Role.INPUT,main),
            new WorldLogicRecipes.Slot(role,support),
            new WorldLogicRecipes.Slot(WorldLogicRecipes.Role.OUTPUT,List.of(output))),
            List.of("worldlogicprimitive.processing.hands","worldlogicprimitive.processing.sneak"));
    }
}
