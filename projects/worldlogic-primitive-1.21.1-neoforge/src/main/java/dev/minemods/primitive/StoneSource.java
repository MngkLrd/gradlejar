package dev.minemods.primitive;

import dev.minemods.worldlogic.api.PhysicalMaterials;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import java.util.*;

enum StoneSource {
    FLINT("flint","minecraft:flint","minecraft:block/deepslate"),
    STONE("stone","minecraft:stone","minecraft:block/stone"),
    COBBLESTONE("cobblestone","minecraft:cobblestone","minecraft:block/cobblestone"),
    CALCITE("calcite","minecraft:calcite","minecraft:block/calcite"),
    SHALE("shale","worldlogic:shale","worldlogic:block/shale"),
    DEEPSLATE("deepslate","minecraft:cobbled_deepslate","minecraft:block/cobbled_deepslate");
    final String id; final ResourceLocation ingredient,texture;
    StoneSource(String id,String ingredient,String texture){this.id=id;this.ingredient=ResourceLocation.parse(ingredient);this.texture=ResourceLocation.parse(texture);}
    Item input(){return BuiltInRegistries.ITEM.get(ingredient);}
    String blankId(){return this==FLINT?"stone_workpiece":"stone_workpiece_"+id;}
    static StoneSource parse(String id){for(var s:values())if(s.id.equals(id))return s;return FLINT;}
    static StoneSource of(ItemStack stack){
        for(var s:values())if(stack.is(Primitive.blank(s)))return s;
        var data=stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        return data==null?FLINT:parse(data.copyTag().getString("worldlogicprimitive_source"));
    }
    List<PhysicalMaterials.Component> parts(double fraction){
        if(!Double.isFinite(fraction)||fraction<=0)return List.of();
        var flint=PhysicalMaterials.item(new ItemStack(Items.FLINT));
        double target=flint.components().stream().mapToDouble(PhysicalMaterials.Component::volumeM3).sum()*2*fraction;
        Item item=input();if(item==Items.AIR||target<=0)return List.of();
        var profile=item instanceof BlockItem b?PhysicalMaterials.block(b.getBlock().defaultBlockState()):PhysicalMaterials.item(new ItemStack(item));
        double total=profile.components().stream().mapToDouble(PhysicalMaterials.Component::volumeM3).sum();
        if(total<=0||profile.evidence()==PhysicalMaterials.Evidence.UNKNOWN)return List.of();
        return profile.components().stream().map(c->new PhysicalMaterials.Component(c.materialId(),c.volumeM3()*target/total)).toList();
    }
    ResourceLocation guiTexture(){return ResourceLocation.fromNamespaceAndPath(texture.getNamespace(),"textures/"+texture.getPath()+".png");}
}
