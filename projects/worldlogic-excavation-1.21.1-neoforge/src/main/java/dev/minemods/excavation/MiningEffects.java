package dev.minemods.excavation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
/** Native sounds/particles: no redistributed Mojang samples or physical-property duplication. */
final class MiningEffects {
    static String soundFamily(NotchGeometry.Fabric fabric){
        return switch(fabric){
            case ANGULAR->"stone";case SCALLOPED->"calcite";case LAMINATED->"deepslate";
            case CRUMBLY->"tuff";case GLASSY->"glass";case SOIL->"gravel";default->"stone";
        };
    }
    static SoundEvent sound(NotchGeometry.Fabric fabric,boolean crack){
        String path="block."+soundFamily(fabric)+(crack?".break":".hit");
        return BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.withDefaultNamespace(path));
    }
    static void emit(ServerLevel level,BlockPos pos,Vec3 at,Direction face,BlockState original,Catalog.Spec spec,NotchGeometry.Fabric fabric,boolean complete){
        var rng=level.random;
        var hit=spec.soil()?original.getSoundType().getHitSound():sound(fabric,false);
        var crack=spec.soil()?original.getSoundType().getBreakSound():sound(fabric,true);
        level.playSound(null,pos,hit,SoundSource.BLOCKS,.75f,.91f+rng.nextFloat()*.17f);
        // Final vanilla destruction already emits the break sound. Only intermediate chips add a quiet crack.
        if(!complete)level.playSound(null,pos,crack,SoundSource.BLOCKS,.28f,.95f+rng.nextFloat()*.22f);
        double x=at.x+face.getStepX()*.04,y=at.y+face.getStepY()*.04,z=at.z+face.getStepZ()*.04;
        // Actual source block fragments; host dust uses the actual host's texture for ores.
        var host=original;
        if(spec.ore()){
            String id=spec.host().replace(":block/",":").replace("_side","");
            var b=BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
            if(!b.defaultBlockState().isAir())host=b.defaultBlockState();
        }
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,original),x,y,z,complete?13:7,.10,.10,.10,.13);
        level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST,host),x,y,z,fabric==NotchGeometry.Fabric.CRUMBLY?9:4,.13,.09,.13,.015);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,host),x,y,z,complete?12:5,.18,.12,.18,.035);
    }
}
