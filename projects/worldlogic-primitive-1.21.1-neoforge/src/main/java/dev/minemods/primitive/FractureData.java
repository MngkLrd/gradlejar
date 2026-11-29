package dev.minemods.primitive;
import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.Tool;
import dev.minemods.worldlogic.api.PhysicalMaterials;

final class FractureData {
    static final String KEY="worldlogicprimitive_fracture";
    private FractureData(){}
    static Optional<FractureGeometry.Shape> read(ItemStack stack){
        if(stack.isEmpty()||!Primitive.isBlank(stack)&&Primitive.toolKind(stack).isEmpty())return Optional.empty();
        var data=stack.get(DataComponents.CUSTOM_DATA);if(data==null)return Optional.empty();
        var root=data.copyTag();if(!root.contains(KEY,Tag.TAG_COMPOUND))return Optional.empty();
        var n=root.getCompound(KEY);int schema=n.getInt("schema");if((schema!=1&&schema!=2)||!n.contains("seed",Tag.TAG_INT)||!n.contains("cuts",Tag.TAG_INT_ARRAY)||!n.contains("damage",Tag.TAG_INT)||!n.contains("revision",Tag.TAG_INT))return Optional.empty();
        int[] values=n.getIntArray("cuts");if(values.length%4!=0||values.length>FractureGeometry.MAX_CUTS*4)return Optional.empty();
        try{
            var cuts=new ArrayList<FractureGeometry.Plane>();
            for(int i=0;i<values.length;i+=4)cuts.add(new FractureGeometry.Plane(values[i],values[i+1],values[i+2],values[i+3]));
            var cracks=new ArrayList<FractureGeometry.Crack>();
            if(schema==2){
                if(!n.contains("cracks",Tag.TAG_INT_ARRAY))return Optional.empty();
                int[] raw=n.getIntArray("cracks");
                if(raw.length%8!=0||raw.length>8*FractureGeometry.MAX_CRACKS)return Optional.empty();
                for(int i=0;i<raw.length;i+=8)cracks.add(new FractureGeometry.Crack(new FractureGeometry.Plane(raw[i],raw[i+1],raw[i+2],raw[i+3]),raw[i+4],raw[i+5],raw[i+6],raw[i+7]));
            }
            return Optional.of(new FractureGeometry.Shape(n.getInt("seed"),cuts,n.getInt("damage"),n.getInt("revision"),cracks));
        }catch(IllegalArgumentException ex){return Optional.empty();}
    }
    static void write(ItemStack stack,FractureGeometry.Shape shape){
        var data=stack.get(DataComponents.CUSTOM_DATA);var root=data==null?new CompoundTag():data.copyTag();
        var n=new CompoundTag();n.putInt("schema",2);n.putInt("seed",shape.seed());n.putInt("damage",shape.damage());n.putInt("revision",shape.revision());
        int[] values=new int[shape.cuts().size()*4];int i=0;
        for(var p:shape.cuts()){values[i++]=p.x();values[i++]=p.y();values[i++]=p.z();values[i++]=p.d();}
        n.putIntArray("cuts",values);
        int[] cracks=new int[shape.cracks().size()*8];i=0;
        for(var c:shape.cracks()){var p=c.plane();cracks[i++]=p.x();cracks[i++]=p.y();cracks[i++]=p.z();cracks[i++]=p.d();cracks[i++]=c.x();cracks[i++]=c.y();cracks[i++]=c.z();cracks[i++]=c.severity();}
        n.putIntArray("cracks",cracks);root.put(KEY,n);stack.set(DataComponents.CUSTOM_DATA,CustomData.of(root));
    }
    static ItemStack tool(FractureGeometry.Shape s){return tool(s,FractureGeometry.ToolKind.PICKAXE);}
    static ItemStack tool(FractureGeometry.Shape s,FractureGeometry.ToolKind kind){return tool(s,kind,StoneSource.FLINT,new ItemStack(Primitive.LASH.get()));}
    static ItemStack tool(FractureGeometry.Shape s,FractureGeometry.ToolKind kind,StoneSource source,ItemStack binding){
        var q=FractureGeometry.evaluate(s,kind);if(!q.usable())throw new IllegalArgumentException("unusable shape");
        var out=new ItemStack(Primitive.toolItem(kind));write(out,s);
        var root=out.get(DataComponents.CUSTOM_DATA).copyTag();
        root.putString("worldlogicprimitive_source",source.id);
        root.putString("worldlogicprimitive_binding",net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(binding.getItem()).toString());
        out.set(DataComponents.CUSTOM_DATA,CustomData.of(root));
        if(source!=StoneSource.FLINT)out.set(DataComponents.ITEM_NAME,net.minecraft.network.chat.Component.translatable("worldlogicprimitive.tool."+source.id+"."+kind.id()));
        out.set(DataComponents.MAX_DAMAGE,q.durability());out.set(DataComponents.DAMAGE,0);
        var nativeTool=out.get(DataComponents.TOOL);if(nativeTool==null)throw new IllegalStateException("missing native tool");
        if(kind!=FractureGeometry.ToolKind.SWORD)
            out.set(DataComponents.TOOL,new Tool(nativeTool.rules().stream().map(r->new Tool.Rule(r.blocks(),r.speed().map(x->(float)q.speed()),r.correctForDrops())).toList(),nativeTool.defaultMiningSpeed(),nativeTool.damagePerBlock()));
        var tier=((net.minecraft.world.item.TieredItem)out.getItem()).getTier();
        var attrs=switch(kind){
            case SWORD -> net.minecraft.world.item.SwordItem.createAttributes(tier,(int)Math.round(q.attackDamage()),(float)q.attackSpeed());
            case AXE -> net.minecraft.world.item.AxeItem.createAttributes(tier,(float)q.attackDamage(),(float)q.attackSpeed());
            case HOE -> net.minecraft.world.item.HoeItem.createAttributes(tier,-1.0F,(float)q.attackSpeed());
            case PICKAXE -> net.minecraft.world.item.PickaxeItem.createAttributes(tier,1.0F,-2.8F);
        };
        out.set(DataComponents.ATTRIBUTE_MODIFIERS,attrs);
        return out;
    }
    /** Use actual source components and Core's mass calculation, no duplicate density tables. */
    static Optional<PhysicalMaterials.IndividualItem> physical(ItemStack stack){
        return read(stack).flatMap(s->{
            double fraction=FractureGeometry.quality(s).remaining();
            if(fraction<=0)return Optional.empty();
            var parts=new ArrayList<PhysicalMaterials.Component>();
            parts.addAll(StoneSource.of(stack).parts(fraction));
            if(parts.isEmpty())return Optional.empty();
            if(Primitive.toolKind(stack).isPresent()){
                parts.addAll(PhysicalMaterials.item(new ItemStack(net.minecraft.world.item.Items.STICK)).components());
                var data=stack.get(DataComponents.CUSTOM_DATA);
                String binding=data==null?"":data.copyTag().getString("worldlogicprimitive_binding");
                var key=net.minecraft.resources.ResourceLocation.tryParse(binding);
                var item=key==null||binding.isEmpty()?Items.STRING:net.minecraft.core.registries.BuiltInRegistries.ITEM.get(key);
                if(item!=Items.AIR)parts.addAll(PhysicalMaterials.item(new ItemStack(item)).components());
            }
            if(parts.isEmpty())return Optional.empty();
            double mass=PhysicalMaterials.evaluate(new PhysicalMaterials.ObjectProfile(parts,PhysicalMaterials.Evidence.EXPLICIT),PhysicalMaterials.State.reference()).massKg();
            return Double.isFinite(mass)&&mass>0?Optional.of(new PhysicalMaterials.IndividualItem(mass,parts)):Optional.empty();
        });
    }
}
