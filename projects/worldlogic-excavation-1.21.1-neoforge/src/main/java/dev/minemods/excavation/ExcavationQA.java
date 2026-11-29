package dev.minemods.excavation;
import java.util.*;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

final class ExcavationQA {
    private static FakePlayer observedPlayer;
    private static BlockPos observedPos;
    private static boolean deny,probeObserved;
    static void observeBreak(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent e){
        if(observedPlayer==null||e.getPlayer()!=observedPlayer||!e.getPos().equals(observedPos))return;
        probeObserved=dev.minemods.worldlogic.api.WorldLogicBreaks.isProtectionProbe(e);
        if(deny)e.setCanceled(true);
    }
    private static double fatigue(FakePlayer p){return dev.minemods.worldlogic.api.WorldLogicApi.fatigue(p).fatiguePercent();}
    private static void clear(FakePlayer p){dev.minemods.worldlogic.api.WorldLogicApi.recoverExertion(p,100);}
    private static void check(boolean test,String message){if(!test)throw new IllegalStateException(message);}
    static void register(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("wlexcavation")
          .then(Commands.literal("timing").executes(c->showTiming(c.getSource())))
          .then(Commands.literal("qa").requires(s->s.hasPermission(2)).then(Commands.argument("pos",BlockPosArgument.blockPos())
            .then(Commands.argument("case",StringArgumentType.word()).executes(c->{
                var l=c.getSource().getLevel();var p=BlockPosArgument.getLoadedBlockPos(c,"pos");String name=StringArgumentType.getString(c,"case");
                try{
                    run(l,p,name);c.getSource().sendSuccess(()->Component.literal("Excavation QA PASS "+name),false);return 1;
                }catch(RuntimeException failure){c.getSource().sendFailure(Component.literal("Excavation QA FAIL "+name+": "+failure.getMessage()));return 0;}
            })))));
    }
    private static int showTiming(net.minecraft.commands.CommandSourceStack source)throws com.mojang.brigadier.exceptions.CommandSyntaxException{
        var player=source.getPlayerOrException();
        var hit=player.pick(player.blockInteractionRange(),1f,false);
        if(!(hit instanceof net.minecraft.world.phys.BlockHitResult b)||hit.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK||!Excavation.target(player.serverLevel().getBlockState(b.getBlockPos()))){
            source.sendFailure(Component.translatable("worldlogicexcavation.timing.no_target"));return 0;
        }
        var timing=Excavation.timing(player,b.getBlockPos());
        if(timing.isEmpty()){source.sendFailure(Component.translatable("worldlogicexcavation.timing.wrong_tool"));return 0;}
        var t=timing.get();
        var original=Catalog.spec(player.serverLevel().getBlockState(b.getBlockPos())).original();
        double fatigue=dev.minemods.worldlogic.api.WorldLogicApi.fatigue(player).fatiguePercent();
        source.sendSuccess(()->Component.translatable("worldlogicexcavation.timing.result",original.getBlock().getName(),t.hits(),
            String.format(java.util.Locale.ROOT,"%.2f",t.hits()==1?0:t.targetTicks()/20d),
            String.format(java.util.Locale.ROOT,"%.2f",t.vanillaTicks()/20d),
            String.format(java.util.Locale.ROOT,"%.1f",fatigue)),false);return 1;
    }
    private static void aim(FakePlayer fake,BlockPos p,boolean south){
        fake.setPos(p.getX()+.5,p.getY()+.5-fake.getEyeHeight(),p.getZ()+.5+(south?2.5:-2.5));
        fake.setYRot(south?180:0);fake.setYHeadRot(south?180:0);fake.setXRot(0);fake.setOnGround(true);
    }
    private static List<ItemEntity> drops(ServerLevel l,BlockPos p){return l.getEntitiesOfClass(ItemEntity.class,new AABB(p).inflate(2));}
    private static int oreUnits(ServerLevel l,BlockPos p,Catalog.Spec spec){return drops(l,p).stream().mapToInt(e->Catalog.units(e.getItem(),spec.family())).sum();}
    private static void integration(ServerLevel l,BlockPos pos,FakePlayer fake,net.minecraft.world.level.block.state.BlockState original,ItemStack tool,ExcavationApi.Contract api){
        var core=dev.minemods.worldlogic.api.WorldLogicCapabilities.find(dev.minemods.worldlogic.api.WorldLogicExcavation.KEY,1).orElseThrow();
        Excavation.verifyMineralProducts();
        // Measure the actual Core multiplier via its public API rather than private NBT.
        clear(fake);dev.minemods.worldlogic.api.WorldLogicApi.addExertion(fake,1);
        double factor=fatigue(fake);clear(fake);check(factor>0,"Core exertion must be enabled");
        double initial=fatigue(fake);int wear=tool.getDamageValue();
        observedPlayer=fake;observedPos=pos.immutable();deny=true;probeObserved=false;
        try{
            check(api.strike(fake,pos).status()==ExcavationApi.Status.DENIED,"Late denied strike");
            check(probeObserved&&fatigue(fake)==initial&&tool.getDamageValue()==wear&&l.getBlockState(pos).equals(original)&&drops(l,pos).isEmpty(),"Denied probe has zero side effects");
            deny=false;
            var timing=api.timing(fake,pos).orElseThrow();check(timing.hits()>1,"Fixture must need multiple strikes");
            for(int i=0;i<timing.hits();i++){
                Excavation.qaReset(fake);aim(fake,pos,false);
                var actual=l.getBlockState(pos);
                var target=core.inspectOriginal(l,pos,original,tool).orElseThrow();
                check(target.state().equals(original)&&!target.constituents().isEmpty()&&l.getBlockState(pos).equals(actual),"Proxy inspection preserves original and world");
                var now=api.timing(fake,pos).orElseThrow();
                double before=fatigue(fake);
                var result=api.strike(fake,pos);
                boolean done=result.status()==ExcavationApi.Status.BROKEN;
                check(done||result.status()==ExcavationApi.Status.ACCEPTED,"Integration strike "+result.status());
                double expected=done?Math.min(5,.6+target.vanillaResistance()*.5):Excavation.intermediateEffort(target.vanillaResistance(),now.hits());
                check(Math.abs(fatigue(fake)-before-expected*factor)<1e-6,"Exactly one effort debit, expected "+expected*factor+" got "+(fatigue(fake)-before));
                check(probeObserved!=done,"Only intermediate strike is a probe");
                if(done)return;
                check(api.strike(fake,pos).status()==ExcavationApi.Status.COOLDOWN,"Immediate repeated hit");
                check(Math.abs(fatigue(fake)-before-expected*factor)<1e-6,"Cooldown has zero debit");
            }
            throw new IllegalStateException("Integration did not finish");
        }finally{observedPlayer=null;observedPos=null;deny=false;probeObserved=false;clear(fake);}
    }
    private static void run(ServerLevel l,BlockPos pos,String name){
        var state=l.getBlockState(pos);var spec=Catalog.spec(state);
        check(spec!=null&&!(state.getBlock() instanceof ChipBlock),"Fixture must be a fresh catalog block");
        check(drops(l,pos).isEmpty(),"Dirty item fixture");
        FakePlayer fake=FakePlayerFactory.getMinecraft(l);aim(fake,pos,false);
        var api=dev.minemods.worldlogic.api.WorldLogicCapabilities.find(ExcavationApi.KEY,0).orElseThrow();
        ItemStack tool=name.equals("hands")?ItemStack.EMPTY:new ItemStack(spec.soil()?(name.equals("soilfast")?Items.DIAMOND_SHOVEL:Items.IRON_SHOVEL):name.equals("bad")?Items.WOODEN_PICKAXE:name.equals("iron")||name.equals("switch")?Items.IRON_PICKAXE:Items.DIAMOND_PICKAXE);
        fake.setItemSlot(EquipmentSlot.MAINHAND,tool);Excavation.qaReset(fake);clear(fake);
        if(name.equals("integration")){integration(l,pos,fake,state,tool,api);return;}
        if(name.equals("hands")){
            check(!Excavation.intercept(state,tool)&&api.timing(fake,pos).isEmpty(),"Bare hand must keep vanilla soil path");
            check(api.strike(fake,pos).status()==ExcavationApi.Status.WRONG_TOOL&&l.getBlockState(pos).equals(state),"No hand layer");
            check(fake.gameMode.destroyBlock(pos)&&l.getBlockState(pos).isAir(),"Bare hand native final break");
            return;
        }
        if(name.startsWith("fabric_")){
            var core=dev.minemods.worldlogic.api.WorldLogicCapabilities.find(dev.minemods.worldlogic.api.WorldLogicExcavation.KEY,1).orElseThrow();
            var target=core.inspectOriginal(l,pos,state,tool).orElseThrow();
            var expected=NotchGeometry.Fabric.valueOf(name.substring(7).toUpperCase(java.util.Locale.ROOT));
            check(RockFabric.from(target)==expected,"Core material fabric selection");
            check(MiningEffects.sound(expected,false)!=null&&MiningEffects.sound(expected,true)!=null,"Native audio event");
            fake.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.WOODEN_PICKAXE));
            if(state.requiresCorrectToolForDrops()&&!fake.getMainHandItem().isCorrectToolForDrops(state))fake.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_PICKAXE));
            var result=api.strike(fake,pos);
            var key=result.remaining().orElseThrow().geometryKey();
            int stamp=Integer.parseInt(key.substring(6,11),16);
            check((stamp>>>19)==1&&((stamp>>>16)&7)==7&&(Integer.parseInt(key.substring(11,15),16)&7)==expected.ordinal(),"Persisted distinct shape");
            return;
        }
        if(name.equals("session")){
            fake.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_PICKAXE));
            StrikeNetwork.clearSession(fake);
            check(StrikeNetwork.acceptRequestTick(fake),"First packet admitted");
            check(!StrikeNetwork.acceptRequestTick(fake),"Same-tick packet rejected");
            check(api.strike(fake,pos).status()==ExcavationApi.Status.ACCEPTED,"Session fixture accepted strike");
            check(Excavation.hasRetainedTarget(fake,pos),"Retained target recorded");
            check(Excavation.ticksUntilReady(fake)>0,"Cadence recorded");
            StrikeNetwork.clearSession(fake);
            check(!Excavation.hasRetainedTarget(fake,pos)&&Excavation.ticksUntilReady(fake)==0,"Session clears aim and cadence");
            check(StrikeNetwork.acceptRequestTick(fake),"New session accepts first packet");
            StrikeNetwork.clearSession(fake);
            return;
        }
        if(name.equals("animation")){
            var animations=dev.minemods.worldlogic.api.WorldLogicCapabilities.find(dev.minemods.worldlogic.api.WorldLogicAnimations.KEY,0)
                .orElseThrow(()->new IllegalStateException("Core animation API v1 rev0 unavailable"));
            for(var entry:MiningAnimationClips.all().entrySet()){
                var registered=animations.clip(entry.getKey()).orElseThrow(()->new IllegalStateException("Missing animation clip "+entry.getKey()));
                check(registered.equals(entry.getValue()),"Core registered clip differs: "+entry.getKey());
            }
            return;
        }
        if(name.equals("retained")){
            fake.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_PICKAXE));
            for(int i=0;i<4;i++){
                Excavation.qaReset(fake);aim(fake,pos,false);
                var result=api.strike(fake,pos);
                check(result.status()==ExcavationApi.Status.ACCEPTED,"Progressive retained hit "+i+" "+result.status());
                var snapshot=result.remaining().orElseThrow();
                check(snapshot.remainingVoxels()==4096-4096*snapshot.work()/180,"Exact voxel progress");
            }
            check(api.inspect(l,pos).orElseThrow().remainingVoxels()==820,"Before fifth impact one fifth remains");
            BlockPos wall=pos.north();
            var prior=l.getBlockState(wall);
            try{
                l.setBlockAndUpdate(wall,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                Excavation.qaReset(fake);aim(fake,pos,false);
                check(api.strike(fake,pos).status()==ExcavationApi.Status.DENIED,"Retained aim cannot mine through wall");
                check(api.inspect(l,pos).orElseThrow().remainingVoxels()==820,"Denied hit unchanged");
            }finally{l.setBlockAndUpdate(wall,prior);}
            Excavation.qaReset(fake);aim(fake,pos,false);
            check(api.strike(fake,pos).status()==ExcavationApi.Status.BROKEN,"Retained target final break");
            check(oreUnits(l,pos,spec)==9,"Conserved ore after retained aim");
            return;
        }
        if(name.equals("seeded")){
            fake.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_PICKAXE));
            var first=api.strike(fake,pos);
            check(first.status()==ExcavationApi.Status.ACCEPTED,"First seeded chip");
            var p1=(ChipProgress)l.getBlockEntity(pos);
            int a=p1.getModelData().get(ChipProgress.MINERAL_SEED);
            BlockPos other=pos.east(3);
            var prior=l.getBlockState(other);
            try{
                l.setBlockAndUpdate(other,state);aim(fake,other,false);Excavation.qaReset(fake);
                check(api.strike(fake,other).status()==ExcavationApi.Status.ACCEPTED,"Second seeded chip");
                var p2=(ChipProgress)l.getBlockEntity(other);
                int b=p2.getModelData().get(ChipProgress.MINERAL_SEED);
                check(a!=b,"Per-block seed");
                int differences=0;
                for(int x=0;x<16;x+=3)for(int y=0;y<16;y+=3)for(int z=0;z<16;z+=3)
                    if(InclusionPattern.visible(x,y,z,a)!=InclusionPattern.visible(x,y,z,b))differences++;
                check(differences>0,"Different spatial inclusions");
            }finally{l.setBlockAndUpdate(other,prior);for(var item:drops(l,other))item.discard();}
            return;
        }
        if(name.equals("inclusions")){
            int visible=0;for(int x=0;x<16;x++)for(int y=0;y<16;y++)for(int z=0;z<16;z++)if(InclusionPattern.visible(x,y,z,0x459ad3))visible++;
            check(visible>0&&visible<4096,"Bounded spatial mineral clusters");
            check(MiningAnimationClips.all().values().stream().allMatch(clip->clip.tracks().stream().anyMatch(track->track.bone().equals("off_hand"))),"Core mining clips include support-hand tracks");
            return;
        }
        if(name.equals("dynamic")){
            fake.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_PICKAXE));
            aim(fake,pos,false);fake.setPos(pos.getX()+.20,fake.getY(),fake.getZ());
            var first=api.strike(fake,pos).remaining().orElseThrow();
            Excavation.qaReset(fake);aim(fake,pos,false);fake.setPos(pos.getX()+.80,fake.getY(),fake.getZ());
            var second=api.strike(fake,pos).remaining().orElseThrow();
            Excavation.qaReset(fake);aim(fake,pos,true);
            var third=api.strike(fake,pos).remaining().orElseThrow();
            check(first.geometryKey().length()==15&&second.geometryKey().startsWith(first.geometryKey())&&third.geometryKey().startsWith(second.geometryKey()),"Every hit persists its localized cut");
            int s1=Integer.parseInt(first.geometryKey().substring(6,11),16),s2=Integer.parseInt(second.geometryKey().substring(15,20),16),s3=Integer.parseInt(third.geometryKey().substring(24,29),16);
            check((s1&7)==2&&(s2&7)==2&&(s3&7)==3,"North and south cuts independently tracked");
            check(Math.abs(((s1>>>3)&15)-((s2>>>3)&15))>=3,"Different crosshair positions");
            check(NotchGeometry.get(third.geometryKey()).remaining()<NotchGeometry.get(second.geometryKey()).remaining(),"Opposite face removes physical volume");
            return;
        }
        if(name.equals("guide")){
            for(String locale:List.of("ru_ru","en_us")){
                String root="/assets/worldlogic/patchouli_books/field_guide/"+locale;
                for(String path:List.of("categories/excavation.json","entries/excavation/overview.json","entries/excavation/tools.json","entries/excavation/energy.json","entries/excavation/resources.json","entries/excavation/soil.json")){
                    try(var in=Excavation.class.getResourceAsStream(root+"/"+path)){
                        check(in!=null,"Missing guide "+locale+"/"+path);
                        check(com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8)).isJsonObject(),"Guide JSON "+path);
                    }catch(java.io.IOException e){throw new IllegalStateException(e);}
                }
            }
            try(var in=Excavation.class.getResourceAsStream("/assets/worldlogicexcavation/textures/gui/excavation_preview.png")){
                check(in!=null,"Generated preview absent");
                var image=javax.imageio.ImageIO.read(in);check(image!=null&&image.getWidth()==256&&image.getHeight()==256,"Preview dimensions");
            }catch(java.io.IOException e){throw new IllegalStateException(e);}
            check(Excavation.class.getResource("/assets/worldlogicexcavation/worldlogic_guide/excavation.json")!=null,"Native guide absent");
            return;
        }
        if(name.equals("contact")){
            var normal=StrikePhysics.contact(1,1,7,5);var grazing=StrikePhysics.contact(.25,.55,4,7);
            check(normal.normalSpeedMps()>grazing.normalSpeedMps()&&normal.penetrationScale()>grazing.penetrationScale(),"Contact affects normal energy and depth");
            var a=NotchGeometry.carve("000000",2,7,8,2,123,normal);
            var b=NotchGeometry.carve("000000",2,7,8,2,123,grazing);
            check(((Integer.parseInt(a.substring(6),16)>>>11)&31)>((Integer.parseInt(b.substring(6),16)>>>11)&31),"Direct blow deeper");
            var pickaxe=MiningAnimationClips.all().get(MiningAnimationClips.id(false,true));
            var mainArm=pickaxe.tracks().stream().filter(track->track.bone().equals("right_arm")).findFirst().orElseThrow();
            check(mainArm.frames().stream().anyMatch(frame->frame.tick()==1)&&mainArm.frames().stream().anyMatch(frame->frame.tick()==2&&Math.abs(frame.pose().rx())>.2f),"Core clip has distinct windup and impact keyframes");
            return;
        }
        if(name.equals("torch")){
            var input=net.minecraft.world.item.crafting.CraftingInput.of(1,2,List.of(Catalog.fragment("coal",1,1),new ItemStack(Items.STICK)));
            var recipe=l.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,input,l).orElseThrow();
            var output=recipe.value().assemble(input,l.registryAccess());
            check(output.is(Items.TORCH)&&output.getCount()==2,"Small coal fragment plus stick must craft two torches");
            return;
        }
        if(name.equals("bad")){
            check(api.strike(fake,pos).status()==ExcavationApi.Status.WRONG_TOOL,"Wrong tier accepted");
            check(l.getBlockState(pos).equals(state)&&drops(l,pos).isEmpty()&&tool.getDamageValue()==0,"Wrong tool changed state/yield/wear");
            check(!fake.gameMode.destroyBlock(pos),"Vanilla bypass");
            return;
        }
        var timing=api.timing(fake,pos).orElseThrow();
        int expected=timing.hits();
        check(timing.targetTicks()<=2L*timing.vanillaTicks(),"Timing cap");
        check(timing.targetTicks()==(long)timing.vanillaTicks()*(spec.ore()?4:3)/2,"Category multiplier");
        int elapsed=0;for(int n=1;n<expected;n++)elapsed+=timing.gapAfter(n);
        check(expected==1||elapsed==timing.targetTicks(),"Exact scheduled duration");
        var expectedSoil=spec.soil()?net.minecraft.world.level.block.Block.getDrops(state,l,pos,null,fake,tool):List.<ItemStack>of();
        int total=0,work=0,used=0;String key="000000";
        for(int i=0;i<9;i++){
            Excavation.qaReset(fake);aim(fake,pos,name.equals("switch")&&(i&1)==1);
            if(spec.soil())fake.setPos(fake.getX(),pos.getY()+.03125-fake.getEyeHeight(),fake.getZ());
            if(name.equals("switch")&&i==1){tool=new ItemStack(Items.DIAMOND_PICKAXE);fake.setItemSlot(EquipmentSlot.MAINHAND,tool);}
            int beforeDamage=tool.getDamageValue();
            var result=api.strike(fake,pos);
            check(result.status()==ExcavationApi.Status.ACCEPTED||result.status()==ExcavationApi.Status.BROKEN,"Strike "+i+" status "+result.status());
            if(!tool.isEmpty())check(tool.getDamageValue()==beforeDamage+1,"Durability must cost exactly one");
            used++;total+=result.emittedOreUnits();
            if(spec.ore()){
                check(result.emittedOreUnits()>0&&oreUnits(l,pos,spec)==total,"Ore reserve/entity yield mismatch");
                check(total<=9,"Reserve exceeded");
            }else check(result.emittedOreUnits()==0,"Stone emitted ore");
            if(result.status()==ExcavationApi.Status.BROKEN){
                check(l.getBlockState(pos).isAir()&&api.inspect(l,pos).isEmpty(),"Final normal break did not remove block");
                if(spec.ore())check(total==9,"Ore total must equal nine units");
                else if(spec.soil()){
                    // Random-sensitive loot (e.g. clay) is deterministic for the selected compact soils.
                    int count=expectedSoil.stream().mapToInt(ItemStack::getCount).sum();
                    check(drops(l,pos).stream().mapToInt(e->e.getItem().getCount()).sum()==count,"Soil final native loot count");
                    for(var stack:expectedSoil)check(drops(l,pos).stream().filter(e->e.getItem().is(stack.getItem())).mapToInt(e->e.getItem().getCount()).sum()==stack.getCount(),"Soil native loot type");
                }else {
                    Item item=BuiltInRegistries.ITEM.get(ResourceLocation.parse(spec.drop()));
                    check(drops(l,pos).stream().filter(e->e.getItem().is(item)).mapToInt(e->e.getItem().getCount()).sum()==1,"Stone must drop one final block");
                }
                if(!name.equals("switch"))check(used==expected,"Unexpected number of strikes: "+used+" expected "+expected);
                if(name.equals("iron"))check(used==5,"Iron calibration");
                if(name.equals("diamond"))check(used==3,"Diamond calibration");
                return;
            }
            var snapshot=result.remaining().orElseThrow();
            check(snapshot.work()>work&&!snapshot.geometryKey().equals(key),"No progressive notch");
            check(NotchGeometry.get(snapshot.geometryKey()).remaining()<NotchGeometry.get(key).remaining(),"Notch has no physical volume change");
            check(l.getBlockState(pos).getBlock() instanceof ChipBlock&&l.getBlockEntity(pos) instanceof ChipProgress,"Missing persistent chip");
            if(!spec.soil())check(NotchGeometry.get(snapshot.geometryKey()).remaining()==4096-4096*snapshot.work()/180,"Work tracks actual removed volume");
            if(spec.soil()){
                var geometry=NotchGeometry.get(snapshot.geometryKey());
                check(geometry.boxes().size()==1&&geometry.remaining()%256==0,"Shovel removes horizontal layers");
                check(!Excavation.intercept(state,ItemStack.EMPTY)&&Excavation.intercept(l.getBlockState(pos),ItemStack.EMPTY),"Unfinished soil protected against bypass");
            }
            if(spec.ore())check(snapshot.remainingOreUnits()==9-total,"API reserve mismatch");
            else check(drops(l,pos).isEmpty(),"Stone dropped early");
            if(i==0){
                check(api.strike(fake,pos).status()==ExcavationApi.Status.COOLDOWN,"Immediate repeated hit accepted");
                check(!fake.gameMode.destroyBlock(pos),"Damaged vanilla bypass");
            }
            key=snapshot.geometryKey();work=snapshot.work();
        }
        throw new IllegalStateException("Did not finish in nine strikes");
    }
}
