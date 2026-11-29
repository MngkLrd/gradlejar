package dev.minemods.excavation;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.tags.ItemTags;
/** Client-only received poses. Weak entity keys survive neither disconnect nor unload. */
public final class MiningAnimationClient {
    private record Start(long nanos,int ticks){}
    private static final WeakHashMap<Player,Start> ACTIVE=new WeakHashMap<>();
    private MiningAnimationClient(){}
    public static void accept(int id,int ticks){
        var mc=Minecraft.getInstance();
        if(mc.level!=null&&mc.level.getEntity(id) instanceof Player p&&ticks>=4&&ticks<=7)
            ACTIVE.put(p,new Start(System.nanoTime(),ticks));
    }
    public static MiningMotion.Pose pose(Player p){
        if(p==null||p.isUsingItem()||!p.getMainHandItem().is(ItemTags.PICKAXES))return null;
        Start s=ACTIVE.get(p);if(s==null)return null;
        float phase=(System.nanoTime()-s.nanos())/(s.ticks()*50_000_000f);
        if(phase<0||phase>=1){ACTIVE.remove(p);return null;}
        return MiningMotion.sample(phase);
    }
}
