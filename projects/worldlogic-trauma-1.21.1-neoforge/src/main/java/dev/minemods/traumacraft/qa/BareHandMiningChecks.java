package dev.minemods.traumacraft.qa;
import dev.minemods.traumacraft.health.*;
import dev.minemods.traumacraft.integration.WorldLogicBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

public final class BareHandMiningChecks {
    private BareHandMiningChecks(){}
    private static void check(boolean ok,String label){if(!ok)throw new IllegalStateException("Bare hand QA: "+label);}
    public static void verify(ServerPlayer p){
        var wood=BareHandMining.Hazard.WOOD;var stone=BareHandMining.Hazard.STONE;
        check(BareHandMining.hazard(Blocks.OAK_LOG.defaultBlockState())==wood,"logs");
        check(BareHandMining.hazard(Blocks.SPRUCE_PLANKS.defaultBlockState())==wood,"planks");
        check(BareHandMining.hazard(Blocks.STONE.defaultBlockState())==stone,"stone");
        check(BareHandMining.hazard(Blocks.COBBLESTONE.defaultBlockState())==stone,"cobble");
        check(BareHandMining.hazard(Blocks.DEEPSLATE.defaultBlockState())==stone,"deepslate");
        check(BareHandMining.hazard(Blocks.DIRT.defaultBlockState())==BareHandMining.Hazard.NONE,"dirt");
        check(BareHandMining.hazard(Blocks.SAND.defaultBlockState())==BareHandMining.Hazard.NONE,"sand");
        check(BareHandMining.hazard(Blocks.OAK_LEAVES.defaultBlockState())==BareHandMining.Hazard.NONE,"leaves");
        check(BareHandMining.risk(Blocks.STONE.defaultBlockState(),new ItemStack(Items.WOODEN_PICKAXE))==BareHandMining.Hazard.NONE,"tool exemption");
        var b=new BodyState();var arm=BodyPart.LEFT_ARM;
        check(BareHandMining.apply(b,arm,wood,.2f)&&b.health(arm)==39&&b.bleeding(arm)==0,"35 percent and roll boundary");
        check(BareHandMining.apply(b,arm,wood,.199f)&&b.health(arm)==18&&b.bleeding(arm)==1,"second block and 20 percent bleeding");
        check(BareHandMining.apply(b,arm,wood,.9f)&&b.health(arm)==0&&b.health(BodyPart.RIGHT_ARM)==60,"third block only local");
        check(!BareHandMining.apply(b,arm,wood,.1f),"destroyed arm no repeated damage");
        b.reset();check(BareHandMining.apply(b,arm,stone,.1f)&&b.health(arm)==0&&b.bleeding(arm)==1,"stone 100 percent");
        var actual=BodyStates.get(p);var main=WorldLogicBridge.mainArm(p);var other=main==BodyPart.RIGHT_ARM?BodyPart.LEFT_ARM:BodyPart.RIGHT_ARM;
        var level=p.serverLevel();var pos=p.blockPosition().offset(1,1,0);var original=level.getBlockState(pos);var held=p.getMainHandItem();
        try{
            actual.reset();p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            level.setBlockAndUpdate(pos,Blocks.OAK_PLANKS.defaultBlockState());
            NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level,pos,level.getBlockState(pos),p));
            check(actual.health(main)==60,"permission probe no injury");
            check(p.gameMode.destroyBlock(pos)&&level.getBlockState(pos).isAir()&&actual.health(main)==39&&actual.health(other)==60,"actual bare wood destruction");
            level.setBlockAndUpdate(pos,Blocks.STONE.defaultBlockState());
            check(p.gameMode.destroyBlock(pos)&&level.getBlockState(pos).isAir()&&actual.health(main)==0,"actual bare stone destruction");
            actual.reset();level.setBlockAndUpdate(pos,Blocks.DIRT.defaultBlockState());
            check(p.gameMode.destroyBlock(pos)&&actual.health(main)==60,"actual dirt no injury");
            level.setBlockAndUpdate(pos,Blocks.OAK_PLANKS.defaultBlockState());
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.WOODEN_AXE));
            check(p.gameMode.destroyBlock(pos)&&actual.health(main)==60,"actual axe no injury");
            p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            p.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            level.setBlockAndUpdate(pos,Blocks.STONE.defaultBlockState());
            check(p.gameMode.destroyBlock(pos)&&actual.health(main)==60,"creative no injury");
        }finally{
            p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            p.setItemInHand(InteractionHand.MAIN_HAND,held);
            level.setBlockAndUpdate(pos,original);actual.reset();BodyStates.flush(p);
        }
    }
}
