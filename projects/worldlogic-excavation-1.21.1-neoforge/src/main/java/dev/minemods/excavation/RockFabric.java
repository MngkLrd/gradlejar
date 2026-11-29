package dev.minemods.excavation;
import dev.minemods.worldlogic.api.WorldLogicExcavation;
import java.util.Comparator;
/** Presentation categories, NOT a material-property table. Core material identity is authoritative.
 * Directional cleavage data requested in #279; until then the horizontal plane is cosmetic. */
final class RockFabric {
    static NotchGeometry.Fabric from(WorldLogicExcavation.Target target){
        var host=target.constituents().stream().max(Comparator.comparingDouble(c->c.component().volumeM3()));
        if(host.isEmpty())return NotchGeometry.Fabric.DEFAULT;
        var m=host.get().material();
        return switch(m.id().getPath()){
            case "slate","shale","gneiss","deepslate"->NotchGeometry.Fabric.LAMINATED;
            case "limestone","calcite"->NotchGeometry.Fabric.SCALLOPED;
            case "granite","diorite","basalt","andesite","blackstone"->NotchGeometry.Fabric.ANGULAR;
            case "obsidian"->NotchGeometry.Fabric.GLASSY;
            default->Double.isFinite(m.porosity())&&m.porosity()>=.15?NotchGeometry.Fabric.CRUMBLY:NotchGeometry.Fabric.DEFAULT;
        };
    }
}
