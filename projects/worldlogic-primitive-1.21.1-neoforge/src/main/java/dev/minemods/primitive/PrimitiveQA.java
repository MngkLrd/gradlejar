package dev.minemods.primitive;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.minemods.worldlogic.api.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import java.util.List;

final class PrimitiveQA {
    private static void check(boolean value,String why){if(!value)throw new IllegalStateException(why);}
    static void register(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("wlprimitive").requires(s->s.hasPermission(2))
          .then(Commands.literal("qa").then(Commands.argument("case",StringArgumentType.word()).executes(c->{
              String name=StringArgumentType.getString(c,"case");
              try{run(c.getSource().getLevel(),name);c.getSource().sendSuccess(()->Component.literal("Primitive QA PASS "+name),false);return 1;}
              catch(RuntimeException failure){c.getSource().sendFailure(Component.literal("Primitive QA FAIL "+name+": "+failure.getMessage()));return 0;}
          }))));
    }
    private static void equip(FakePlayer p,ItemStack main,ItemStack off){
        p.getInventory().clearContent();p.setItemInHand(InteractionHand.MAIN_HAND,main);p.setItemInHand(InteractionHand.OFF_HAND,off);
        p.setShiftKeyDown(true);
        for(Item item:List.of(Items.FLINT,Items.STICK,Items.SUGAR_CANE,Items.VINE,Primitive.FLAKE.get()))p.getCooldowns().removeCooldown(item);
    }
    private static void run(ServerLevel l,String name){
        var api=WorldLogicCapabilities.find(PrimitiveApi.KEY,0).orElseThrow();
        var p=FakePlayerFactory.getMinecraft(l);
        try{
            switch(name){
                case "knap" -> {
                    equip(p,new ItemStack(Items.FLINT,2),new ItemStack(Items.COBBLESTONE));
                    var plan=api.preview(p.getMainHandItem(),p.getOffhandItem()).orElseThrow();
                    plan.output().setCount(9);
                    check(plan.output().getCount()==1,"mutable output");
                    check(api.perform(p)==PrimitiveApi.Outcome.APPLIED,"knapping rejected");
                    check(p.getMainHandItem().getCount()==1&&p.getOffhandItem().is(Items.COBBLESTONE)&&p.getInventory().countItem(Primitive.FLAKE.get())==1,"knapping conservation");
                    check(api.perform(p)==PrimitiveApi.Outcome.COOLDOWN&&p.getMainHandItem().getCount()==1,"repeat charged");
                }
                case "two-flints" -> {
                    equip(p,new ItemStack(Items.FLINT),new ItemStack(Items.FLINT));
                    check(api.perform(p)==PrimitiveApi.Outcome.APPLIED,"two flints");
                    check(p.getOffhandItem().getCount()==1&&p.getInventory().countItem(Primitive.FLAKE.get())==1,"support consumed");
                }
                case "carve" -> {
                    equip(p,new ItemStack(Items.STICK,2),new ItemStack(Primitive.FLAKE.get()));
                    check(api.perform(p)==PrimitiveApi.Outcome.APPLIED,"carve rejected");
                    check(p.getMainHandItem().getCount()==1&&p.getOffhandItem().getDamageValue()==1&&p.getInventory().countItem(Primitive.DIG.get())==1,"carve inputs/output/wear");
                }
                case "strip" -> {
                    for(Item input:List.of(Items.SUGAR_CANE,Items.VINE)){
                        equip(p,new ItemStack(input,2),new ItemStack(Primitive.FLAKE.get()));
                        check(api.perform(p)==PrimitiveApi.Outcome.APPLIED,"strip rejected");
                        check(p.getMainHandItem().getCount()==1&&p.getOffhandItem().getDamageValue()==1&&p.getInventory().countItem(Primitive.LASH.get())==1,"strip inputs/output/wear");
                    }
                }
                case "invalid" -> {
                    equip(p,new ItemStack(Items.DIRT),new ItemStack(Items.FLINT));
                    double before=WorldLogicApi.fatigue(p).fatiguePercent();
                    check(api.perform(p)==PrimitiveApi.Outcome.NO_RECIPE,"invalid pair accepted");
                    check(p.getMainHandItem().is(Items.DIRT)&&p.getOffhandItem().is(Items.FLINT)&&before==WorldLogicApi.fatigue(p).fatiguePercent(),"invalid pair mutated");
                    equip(p,new ItemStack(Items.FLINT),new ItemStack(Items.COBBLESTONE));p.setShiftKeyDown(false);
                    check(api.perform(p)==PrimitiveApi.Outcome.INVALID_PLAYER&&p.getMainHandItem().is(Items.FLINT),"non-sneak mutation");
                }
                case "pickaxe" -> {
                    for(Item binding:List.of(Items.STRING,Primitive.LASH.get())){
                        var input=CraftingInput.of(2,2,List.of(new ItemStack(Primitive.FLAKE.get()),new ItemStack(Items.STICK),new ItemStack(binding),ItemStack.EMPTY));
                        var recipe=l.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,input,l).orElseThrow();
                        var out=recipe.value().assemble(input,l.registryAccess());
                        check(out.is(Primitive.PICK.get())&&out.getCount()==1&&out.getMaxDamage()==48,"wrong output/durability");
                        check(out.isCorrectToolForDrops(net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()),"stone tool compatibility");
                        check(!out.isCorrectToolForDrops(net.minecraft.world.level.block.Blocks.DIAMOND_ORE.defaultBlockState()),"tier bypass");
                    }
                    var wrong=CraftingInput.of(2,2,List.of(new ItemStack(Primitive.FLAKE.get()),new ItemStack(Items.STICK),new ItemStack(Items.DIRT),ItemStack.EMPTY));
                    check(l.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,wrong,l).isEmpty(),"wrong binding accepted");
                }
                case "fracture-geometry" -> FractureVerification.run();
                case "fracture-item" -> {
                    var shape=FractureGeometry.fresh(5);var blank=new ItemStack(Primitive.BLANK.get());FractureData.write(blank,shape);
                    check(FractureData.read(blank.copy()).orElseThrow().equals(shape),"copy did not preserve shape");
                    check(FractureData.read(ItemStack.parse(l.registryAccess(),blank.save(l.registryAccess())).orElseThrow()).orElseThrow().equals(shape),"save round trip");
                    var original=PhysicalMaterials.itemResult(blank).massKg();
                    var random=new java.util.Random(27);boolean found=false;
                    for(int trial=0;trial<20&&!found;trial++){shape=FractureGeometry.fresh(trial);
                        for(int i=0;i<16;i++){var m=FractureGeometry.mesh(shape);var face=m.faces().get(random.nextInt(m.faces().size()));var h=FractureGeometry.strike(shape,face.plane(),face.center(),.3+random.nextDouble()*.4,30+random.nextInt(30),1);
                            if(h.result()==FractureGeometry.Result.SHATTER)break;shape=h.shape();var q=FractureGeometry.quality(shape);if(!q.usable())continue;
                            var tool=FractureData.tool(shape);check(tool.getMaxDamage()==q.durability(),"damage component");
                            var stone=net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();check(Math.abs(tool.getDestroySpeed(stone)-q.speed())<.001,"native speed component");
                            check(!tool.isCorrectToolForDrops(net.minecraft.world.level.block.Blocks.DIAMOND_ORE.defaultBlockState()),"tier bypass");
                            FractureData.write(blank,shape);check(PhysicalMaterials.itemResult(blank).massKg()<original,"mass did not shrink");
                            check(FractureData.read(tool).orElseThrow().equals(shape),"haft lost geometry");found=true;break;
                        }
                    }check(found,"no usable fixture");
                }
                case "integration" -> {
                    for(Item i:List.of(Primitive.FLAKE.get(),Primitive.LASH.get(),Primitive.PICK.get(),Primitive.DIG.get())){
                        var result=PhysicalMaterials.itemResult(new ItemStack(i));
                        check(result.object().evidence()!=PhysicalMaterials.Evidence.UNKNOWN&&Double.isFinite(result.massKg())&&result.massKg()>0,"missing Core material profile "+BuiltInRegistries.ITEM.getKey(i));
                    }
                    check(WorldLogicRecipes.processing().stream().filter(r->r.id().getNamespace().equals(Primitive.ID)).count()==3,"Core processing catalog");
                }
                default -> throw new IllegalArgumentException(name);
            }
        }finally{p.getInventory().clearContent();p.setShiftKeyDown(false);}
    }
}
