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
    private static FractureGeometry.Shape fixture(){
        var random=new java.util.Random(27);
        for(int trial=0;trial<20;trial++){
            var shape=FractureGeometry.fresh(trial);
            for(int i=0;i<16;i++){
                var m=FractureGeometry.mesh(shape);var face=m.faces().get(random.nextInt(m.faces().size()));
                var h=FractureGeometry.strike(shape,face.plane(),face.center(),.3+random.nextDouble()*.4,30+random.nextInt(30),1);
                if(h.result()==FractureGeometry.Result.SHATTER)break;shape=h.shape();
                if(FractureGeometry.quality(shape).usable())return shape;
            }
        }
        throw new IllegalStateException("no usable fixture");
    }
    private static void run(ServerLevel l,String name){
        var api=WorldLogicCapabilities.find(PrimitiveApi.KEY,0).orElseThrow();
        var p=FakePlayerFactory.getMinecraft(l);
        // These two commands intentionally retain the same fake-player held stack across actual server ticks.
        if(name.equals("fracture-start")){
            FractureApi.cancel(p);
            equip(p,new ItemStack(Primitive.BLANK.get()),new ItemStack(Items.FLINT));
            p.getCooldowns().removeCooldown(Primitive.BLANK.get());
            FractureApi.initialize(p.getMainHandItem(),p);
            var s=FractureData.read(p.getMainHandItem()).orElseThrow();var f=FractureGeometry.mesh(s).faces().getFirst();
            check(FractureApi.start(p,s.revision(),999,f.center(),42)==FractureApi.Outcome.REJECTED,"invalid face");
            check(FractureApi.start(p,s.revision()+1,f.plane(),f.center(),42)==FractureApi.Outcome.REJECTED,"stale revision");
            check(FractureApi.startDirected(p,s.revision(),f.plane(),f.center(),42,360)==FractureApi.Outcome.REJECTED,"invalid direction");
            check(FractureApi.startDirected(p,s.revision(),f.plane(),f.center(),42,90)==FractureApi.Outcome.STARTED,"valid directed start");
            check(FractureApi.start(p,s.revision(),f.plane(),f.center(),42)==FractureApi.Outcome.REJECTED,"duplicate start");
            return;
        }
        if(name.equals("fracture-release")){
            try{
                var old=FractureData.read(p.getMainHandItem()).orElseThrow();
                var result=FractureApi.release(p,old.revision());
                check(result==FractureApi.Outcome.CHIP||result==FractureApi.Outcome.CRACK||result==FractureApi.Outcome.GLANCE||result==FractureApi.Outcome.SHATTER,"valid release rejected "+result);
                if(result!=FractureApi.Outcome.SHATTER){var now=FractureData.read(p.getMainHandItem()).orElseThrow();check(now.revision()==old.revision()+1,"revision did not advance");}
                else check(!p.getMainHandItem().is(Primitive.BLANK.get()),"shattered blank survived");
                check(FractureApi.release(p,old.revision())==FractureApi.Outcome.REJECTED,"duplicate release accepted");
                check(p.getOffhandItem().is(Items.FLINT)&&p.getOffhandItem().getCount()==1,"hammer lost");
            }finally{FractureApi.cancel(p);p.getInventory().clearContent();p.setShiftKeyDown(false);}
            return;
        }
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
                    for(Item binding:List.of(Primitive.LASH.get())){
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
                case "fracture-directed" -> FractureVerification.directedChecks();
                case "fracture-tool-profiles" -> FractureVerification.toolChecks();
                case "fracture-materials" -> {
                    var tag=net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,Primitive.key("bindings"));
                    check(!new ItemStack(Items.STRING).is(tag)&&new ItemStack(Primitive.LASH.get()).is(tag),"binding restriction");
                    for(String id:List.of("worldlogicterrain:flax_fiber","worldlogic_thermal:dry_fiber","worldlogic_thermal:plant_thread")){
                        var item=BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(id));
                        if(item==Items.AIR)continue;
                        var binding=new ItemStack(item);
                        check(binding.is(tag),"installed peer binding not accepted "+id);
                        var shape=FractureVerification.toolFixture(FractureGeometry.ToolKind.PICKAXE,0);
                        equip(p,new ItemStack(Primitive.BLANK.get()),new ItemStack(Items.FLINT));
                        p.getCooldowns().removeCooldown(Primitive.BLANK.get());FractureData.write(p.getMainHandItem(),shape);
                        p.getInventory().add(new ItemStack(Items.STICK,1));p.getInventory().add(binding.copy());
                        check(FractureApi.assemble(p,shape.revision())==FractureApi.Outcome.ASSEMBLED,"installed fiber assembly "+id);
                        check(p.getInventory().countItem(item)==0,"fiber not consumed "+id);
                        var data=p.getMainHandItem().get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                        check(data!=null&&data.copyTag().getString("worldlogicprimitive_binding").equals(id),"fiber identity lost "+id);
                    }
                    for(var source:StoneSource.values()){
                        var blank=new ItemStack(Primitive.blank(source));FractureApi.initialize(blank,p);
                        check(StoneSource.of(blank)==source&&FractureData.read(blank).isPresent(),"blank source "+source);
                        check(PhysicalMaterials.itemResult(blank).massKg()>0,"blank mass "+source);
                        var input=source.input();check(input!=Items.AIR,"missing material "+source);
                        check(FractureApi.held(blank,new ItemStack(input)),"hammer source "+source);
                        var shape=FractureVerification.toolFixture(FractureGeometry.ToolKind.PICKAXE,0);
                        var tool=FractureData.tool(shape,FractureGeometry.ToolKind.PICKAXE,source,new ItemStack(Primitive.LASH.get()));
                        var restored=ItemStack.parse(l.registryAccess(),tool.save(l.registryAccess())).orElseThrow();
                        check(StoneSource.of(restored)==source&&FractureData.read(restored).orElseThrow().equals(shape),"material persistence "+source);
                        check(PhysicalMaterials.itemResult(restored).massKg()>0,"tool mass "+source);
                        var slots=source==StoneSource.FLINT?List.of(new ItemStack(input),new ItemStack(input),ItemStack.EMPTY,ItemStack.EMPTY):List.of(new ItemStack(input),ItemStack.EMPTY,ItemStack.EMPTY,new ItemStack(input));
                        var recipe=l.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,CraftingInput.of(2,2,slots),l).orElseThrow();
                        check(recipe.value().assemble(CraftingInput.of(2,2,slots),l.registryAccess()).is(Primitive.blank(source)),"blank recipe "+source);
                    }
                }
                case "fracture-tool-assembly" -> {
                    var contract=WorldLogicCapabilities.find(FractureApi.KEY,2).orElseThrow();
                    for(var kind:FractureGeometry.ToolKind.values()){
                        var s=FractureVerification.toolFixture(kind,0);var q=contract.evaluate(s,kind);
                        equip(p,new ItemStack(Primitive.BLANK.get()),new ItemStack(Items.FLINT));
                        p.getCooldowns().removeCooldown(Primitive.BLANK.get());
                        FractureData.write(p.getMainHandItem(),s);
                        p.getInventory().add(new ItemStack(Items.STICK,2));p.getInventory().add(new ItemStack(Primitive.LASH.get(),2));
                        check(contract.assembleAs(p,s.revision()+1,kind)==FractureApi.Outcome.REJECTED,"stale "+kind);
                        check(contract.assembleAs(p,s.revision(),kind)==FractureApi.Outcome.ASSEMBLED,"assembly "+kind);
                        var out=p.getMainHandItem();
                        check(out.is(Primitive.toolItem(kind))&&out.getMaxDamage()==q.durability(),"native output "+kind);
                        check(FractureData.read(out).orElseThrow().equals(s),"shape lost "+kind);
                        check(p.getInventory().countItem(Items.STICK)==1&&p.getInventory().countItem(Primitive.LASH.get())==1,"cost "+kind);
                        check(PhysicalMaterials.itemResult(out).massKg()>0,"missing physical "+kind);
                        switch(kind){
                            case SWORD -> check(out.getItem() instanceof SwordItem&&out.is(net.minecraft.tags.ItemTags.SWORDS),"sword native");
                            case AXE -> {check(out.getItem() instanceof AxeItem&&out.is(net.minecraft.tags.ItemTags.AXES),"axe native");check(Math.abs(out.getDestroySpeed(net.minecraft.world.level.block.Blocks.OAK_LOG.defaultBlockState())-q.speed())<.001,"axe speed");}
                            case HOE -> {check(out.getItem() instanceof HoeItem&&out.is(net.minecraft.tags.ItemTags.HOES),"hoe native");check(Math.abs(out.getDestroySpeed(net.minecraft.world.level.block.Blocks.NETHER_WART_BLOCK.defaultBlockState())-q.speed())<.001,"hoe speed");}
                            case PICKAXE -> check(out.is(net.minecraft.tags.ItemTags.PICKAXES)&&!out.isCorrectToolForDrops(net.minecraft.world.level.block.Blocks.DIAMOND_ORE.defaultBlockState()),"pick tier");
                        }
                        check(contract.assembleAs(p,s.revision(),kind)==FractureApi.Outcome.REJECTED,"duplicate "+kind);
                    }
                }
                case "fracture-repeat-assembly" -> {
                    var contract=WorldLogicCapabilities.find(FractureApi.KEY,2).orElseThrow();
                    for(var kind:FractureGeometry.ToolKind.values()){
                        FractureApi.cancel(p);
                        var s=FractureVerification.toolFixture(kind,0);
                        equip(p,new ItemStack(Primitive.BLANK.get()),new ItemStack(Items.FLINT));
                        p.getCooldowns().removeCooldown(Primitive.BLANK.get());
                        FractureApi.initialize(p.getMainHandItem(),p);FractureData.write(p.getMainHandItem(),s);
                        p.getInventory().add(new ItemStack(Items.STICK,2));p.getInventory().add(new ItemStack(Primitive.LASH.get(),2));
                        check(contract.assembleAs(p,s.revision(),kind)==FractureApi.Outcome.ASSEMBLED,"first assembly "+kind);
                        var first=p.getMainHandItem().copy();
                        check(first.is(Primitive.toolItem(kind))&&FractureData.read(first).orElseThrow().equals(s),"first output "+kind);
                        check(p.getInventory().add(first.copy()),"first tool could not be retained "+kind);
                        var secondBlank=new ItemStack(Primitive.blank(StoneSource.FLINT));
                        FractureApi.initialize(secondBlank,p);FractureData.write(secondBlank,s);
                        p.setItemInHand(InteractionHand.MAIN_HAND,secondBlank);
                        check(contract.assembleAs(p,s.revision(),kind)==FractureApi.Outcome.ASSEMBLED,"second assembly "+kind);
                        var second=p.getMainHandItem();
                        check(second.is(Primitive.toolItem(kind))&&FractureData.read(second).orElseThrow().equals(s),"second output "+kind);
                        check(p.getInventory().countItem(Primitive.toolItem(kind))==2,"both outputs retained "+kind);
                        check(p.getInventory().countItem(Items.STICK)==0&&p.getInventory().countItem(Primitive.LASH.get())==0,"second material debit "+kind);
                        check(contract.assembleAs(p,s.revision(),kind)==FractureApi.Outcome.REJECTED,"assembled output reused "+kind);
                    }
                }
                case "fracture-cracks-save" -> {
                    var s=FractureGeometry.fresh(19);var face=FractureGeometry.mesh(s).faces().getFirst();
                    var crack=FractureGeometry.Crack.of(FractureGeometry.Plane.of(face.normal(),face.normal().dot(face.center())-.05),face.center(),500);
                    var damaged=new FractureGeometry.Shape(s.seed(),s.cuts(),150,1,java.util.List.of(crack));
                    var blank=new ItemStack(Primitive.BLANK.get());FractureData.write(blank,damaged);
                    var restored=ItemStack.parse(l.registryAccess(),blank.save(l.registryAccess())).orElseThrow();
                    check(FractureData.read(restored).orElseThrow().equals(damaged),"crack persistence");
                    var legacy=new net.minecraft.nbt.CompoundTag();legacy.putInt("schema",1);legacy.putInt("seed",19);legacy.putIntArray("cuts",new int[0]);legacy.putInt("damage",150);legacy.putInt("revision",1);
                    var root=new net.minecraft.nbt.CompoundTag();root.put(FractureData.KEY,legacy);
                    blank.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.of(root));
                    var oldShape=FractureData.read(blank).orElseThrow();check(oldShape.damage()==150&&oldShape.cracks().isEmpty(),"old state migration");
                    FractureData.write(blank,oldShape);check(FractureData.read(blank).orElseThrow().equals(oldShape),"migration round trip");
                    check(WorldLogicCapabilities.find(FractureApi.KEY,1).isPresent(),"directed contract missing");
                }
                case "fracture-assembly" -> {
                    equip(p,new ItemStack(Primitive.BLANK.get()),new ItemStack(Items.FLINT));
                    p.getCooldowns().removeCooldown(Primitive.BLANK.get());
                    var shape=fixture();FractureData.write(p.getMainHandItem(),shape);
                    check(FractureApi.assemble(p,shape.revision())==FractureApi.Outcome.REJECTED,"assembled without resources");
                    p.getInventory().add(new ItemStack(Items.STICK,2));p.getInventory().add(new ItemStack(Items.STRING,2));
                    check(FractureApi.assemble(p,shape.revision())==FractureApi.Outcome.REJECTED,"vanilla string accepted");
                    check(p.getInventory().countItem(Items.STRING)==2&&p.getInventory().countItem(Items.STICK)==2,"rejected inputs consumed");
                    p.getInventory().clearContent();equip(p,new ItemStack(Primitive.BLANK.get()),new ItemStack(Items.FLINT));FractureData.write(p.getMainHandItem(),shape);
                    p.getInventory().add(new ItemStack(Items.STICK,2));p.getInventory().add(new ItemStack(Primitive.LASH.get(),2));
                    check(FractureApi.assemble(p,shape.revision()+1)==FractureApi.Outcome.REJECTED,"assembled stale data");
                    check(FractureApi.assemble(p,shape.revision())==FractureApi.Outcome.ASSEMBLED,"valid haft failed");
                    check(p.getMainHandItem().is(Primitive.PICK.get())&&FractureData.read(p.getMainHandItem()).orElseThrow().equals(shape),"head lost");
                    check(p.getInventory().countItem(Items.STICK)==1&&p.getInventory().countItem(Primitive.LASH.get())==1,"incorrect material consumption");
                    check(FractureApi.assemble(p,shape.revision())==FractureApi.Outcome.REJECTED,"double assembly");
                }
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
