package dev.minemods.worldlogic.fauna.integration;

import dev.minemods.worldlogic.api.WorldLogicFauna;
import dev.minemods.worldlogic.api.WorldLogicCapabilities;
import dev.minemods.worldlogic.fauna.FaunaMod;
import dev.minemods.worldlogic.fauna.animation.FaunaAnimationBridge;
import dev.minemods.worldlogic.fauna.animation.FaunaMotionClips;
import dev.minemods.worldlogic.fauna.api.*;
import dev.minemods.worldlogic.fauna.entity.WildSpeciesEntity;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import java.util.Optional;

/** Operator-only executable integration fixture. Does not insert test entities. */
public final class FaunaIntegrationChecks {
    public static void register(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("worldlogic_fauna")
            .requires(s->s.hasPermission(2)).then(Commands.literal("qa").then(Commands.literal("integration")
                .executes(ctx->{verify(ctx.getSource().getLevel());ctx.getSource().sendSuccess(()->Component.literal("FAUNA_CORE_INTEGRATION_PASSED"),false);return 1;}))));
    }
    static void verify(ServerLevel level){
        var api=CoreFaunaBridge.contract();
        var content=WorldLogicCapabilities.find(FaunaContent.KEY,7).orElseThrow();
        require(content.all().equals(FaunaSpecies.all()),"public content capability");
        for(var profile:content.all()){
            var id=ResourceLocation.parse(profile.id());
            var expected=content.ecologyPreset(profile.id()).orElseThrow();
            var actual=api.profile(id).orElseThrow();
            require(actual.biomes().stream().map(ResourceLocation::toString).collect(java.util.stream.Collectors.toSet()).equals(expected.biomes()),"biomes "+id);
            require(actual.maturityDays()==expected.maturityDays()&&actual.groupLimit()==expected.groupLimit()&&actual.groupLimit()>=3,"profile and capacity for parents plus one child "+id);
            var adult=FaunaMod.types().get(profile).get().create(level);
            require(adult!=null,"entity factory "+id);
            var behavior=api.behavior(adult).orElseThrow().profile();
            var preset=content.behaviorPreset(profile.id()).orElseThrow();
            require(behavior.activity().name().equals(preset.activity().name())&&behavior.groundForaging()==preset.groundForaging()&&
                behavior.fearPlayers()==preset.fearPlayers()&&behavior.territoryRadius()==preset.territoryRadius()&&
                behavior.perceptionRadius()==preset.perceptionRadius(),"Core behavior registration "+id);
            var interaction=api.interactions(adult).orElseThrow().profile();
            var ip=content.interactionPreset(profile.id()).orElseThrow();
            require(interaction.packHunting()==ip.packHunting()&&interaction.maxPack()==ip.maxPack()
                &&interaction.defense().name().equals(ip.defense().name())&&interaction.rivalry()==ip.rivalry(),"Core interaction registration "+id);
            var individual=api.individual(adult).orElseThrow();
            CoreFaunaBridge.syncSex(adult);
            require(adult.isMale()==(individual.sex()==WorldLogicFauna.Sex.MALE),"synced sex presentation "+id);
            require(adult.hasAntlers()==(profile==FaunaSpecies.REINDEER||((profile==FaunaSpecies.RED_DEER||profile==FaunaSpecies.MOOSE||profile==FaunaSpecies.SAIGA)&&adult.isMale())),"species-correct antler visibility "+id);
            adult.applyCoreSex(WorldLogicFauna.Sex.FEMALE);
            require(adult.hasAntlers()==(profile==FaunaSpecies.REINDEER),"adult female antler visibility "+id);
            adult.applyCoreSex(WorldLogicFauna.Sex.MALE);
            require(adult.isMale()&&adult.hasAntlers()==((profile==FaunaSpecies.RED_DEER||profile==FaunaSpecies.MOOSE||profile==FaunaSpecies.SAIGA||profile==FaunaSpecies.REINDEER)),"adult male antler visibility "+id);
            adult.applyCoreSex(individual.sex());
            var animation=FaunaAnimationBridge.contract();
            var routines=dev.minemods.worldlogic.fauna.animation.FaunaRoutineClips.forSpecies(profile.path());
            for(var entry:routines.entrySet()){
                var clipId=FaunaAnimationBridge.routineId(profile.path(),entry.getKey());
                require(animation.routineClip(id,entry.getKey()).orElseThrow().equals(clipId),"Core species routine routing "+id+"/"+entry.getKey());
                require(animation.clip(clipId).orElseThrow().equals(entry.getValue()),"Core species routine clip "+clipId);
                if(entry.getKey()==dev.minemods.worldlogic.api.WorldLogicAnimations.Routine.REST){
                    var clip=entry.getValue();
                    require(clip.loop()&&clip.fadeInTicks()==16&&clip.fadeOutTicks()==12,"recumbent rest transitions "+id);
                    require(clip.tracks().stream().anyMatch(t->t.bone().equals("ground_root"))&&clip.tracks().stream().filter(t->t.bone().endsWith("_leg")||t.bone().endsWith("_shin")).count()==8,"all four legs articulate "+id);
                }
                require(animation.play(adult,clipId,1,entry.getValue().lengthTicks()).isEmpty(),"unspawned routine action rejected "+clipId);
            }
            var expectedClip=FaunaMotionClips.attack(profile.path());
            require(animation.clip(FaunaAnimationBridge.id(profile.path())).equals(expectedClip),"Core action clip registration "+id);
            require(animation.playback(adult).isEmpty(),"unspawned entity has no animation "+id);
            if(expectedClip.isPresent())require(animation.play(adult,FaunaAnimationBridge.id(profile.path()),60,expectedClip.get().lengthTicks()).isEmpty(),"unspawned action rejected "+id);
            var before=api.snapshot(adult,null).orElseThrow();
            require(before.nativeReproduction()&&before.stage()==WorldLogicFauna.LifeStage.ADULT,"Core lifecycle "+id);
            var adapter=CoreFaunaBridge.lifecycle();
            require(adapter.offspring(level,adult,Optional.of(adult))==null,"self mating rejected "+id);
            var otherProfile=profile==FaunaSpecies.RED_DEER?FaunaSpecies.BROWN_BEAR:FaunaSpecies.RED_DEER;
            var other=FaunaMod.types().get(otherProfile).get().create(level);
            require(other!=null&&adapter.offspring(level,adult,Optional.of(other))==null,"cross-species mating rejected "+id);
            adult.setTarget(adult);
            require(adult.getTarget()==null&&!adult.doHurtTarget(adult),"self target and attack rejected "+id);
            if(profile.attack()==0){
                adult.setTarget(other);
                require(adult.getTarget()==null&&!adult.doHurtTarget(other),"passive adult melee rejected "+id);
            }
            var child=adapter.offspring(level,adult,Optional.empty());
            require(child instanceof WildSpeciesEntity&&child!=adult&&child.getType()==adult.getType()&&!child.isAddedToLevel(),"unadded offspring "+id);
            var juvenile=(WildSpeciesEntity)child;
            CoreFaunaBridge.lifecycle().applyStage(juvenile,WorldLogicFauna.LifeStage.JUVENILE);
            require(juvenile.isBaby()&&juvenile.getAttributeValue(Attributes.SCALE)<.6&&juvenile.getAttributeValue(Attributes.ATTACK_DAMAGE)==0,"juvenile presentation "+id);
            require(juvenile.getBbWidth()<adult.getBbWidth()*.7&&juvenile.getBbWidth()>adult.getBbWidth()*.4,"single juvenile hitbox scale "+id);
            juvenile.setTarget(adult);require(juvenile.getTarget()==null,"juvenile targeting rejected "+id);
            require(!juvenile.doHurtTarget(adult),"juvenile melee rejected "+id);
            require(adapter.offspring(level,juvenile,Optional.empty())==null&&adapter.offspring(level,adult,Optional.of(juvenile))==null,"juvenile reproduction rejected "+id);
            var presentation=new net.minecraft.nbt.CompoundTag();
            juvenile.addAdditionalSaveData(presentation);
            var restored=FaunaMod.types().get(profile).get().create(level);
            require(restored!=null,"presentation reload factory "+id);
            restored.readAdditionalSaveData(presentation);
            require(restored.isBaby()&&Math.abs(restored.getAttributeValue(Attributes.SCALE)-.55)<.01&&restored.getAttributeValue(Attributes.ATTACK_DAMAGE)==0,"juvenile presentation reload "+id);
            juvenile.applyCoreSex(WorldLogicFauna.Sex.MALE);require(!juvenile.hasAntlers(),"juvenile antler suppression "+id);
            CoreFaunaBridge.lifecycle().applyStage(juvenile,WorldLogicFauna.LifeStage.OLD);
            require(juvenile.isOld()&&!juvenile.isBaby()&&juvenile.getAttributeValue(Attributes.MOVEMENT_SPEED)<profile.speed(),"old presentation "+id);
            CoreFaunaBridge.lifecycle().applyStage(juvenile,WorldLogicFauna.LifeStage.ADULT);
            require(!juvenile.isBaby()&&!juvenile.isOld()&&Math.abs(juvenile.getAttributeValue(Attributes.SCALE)-1)<.01&&Math.abs(juvenile.getAttributeValue(Attributes.MOVEMENT_SPEED)-profile.speed())<.0001&&Math.abs(juvenile.getAttributeValue(Attributes.ATTACK_DAMAGE)-profile.attack())<.0001,"adult restoration "+id);
            var unknown=api.population(level,new BlockPos(29000000,80,29000000),id).orElseThrow();
            require(!unknown.fullyLoaded()&&unknown.wild()==-1&&unknown.managed()==-1,"unloaded region is unknown "+id);
            require(api.habitat(level,new BlockPos(29000000,80,29000000),id).isEmpty(),"no force load "+id);
        }
        require(api.profile(ResourceLocation.parse("worldlogic_fauna:missing")).isEmpty(),"unknown species");
    }
    private static void require(boolean value,String what){if(!value)throw new IllegalStateException("Fauna integration: "+what);}
    private FaunaIntegrationChecks(){}
}
