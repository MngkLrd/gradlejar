package dev.minemods.riverweir.menu;

import dev.minemods.riverweir.blockentity.WeirPostTileEntity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.IGuiHandler;

public final class GuiHandler implements IGuiHandler {
    public static final int ID = 0;

    @Override public Object getServerGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        if (id != ID) return null;
        if (!(world.getTileEntity(new net.minecraft.util.math.BlockPos(x, y, z)) instanceof WeirPostTileEntity)) return null;
        return new ContainerWeir(player.inventory,
            (WeirPostTileEntity)world.getTileEntity(new net.minecraft.util.math.BlockPos(x, y, z)));
    }

    @Override public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        if (id != ID) return null;
        if (!(world.getTileEntity(new net.minecraft.util.math.BlockPos(x, y, z)) instanceof WeirPostTileEntity)) return null;
        ContainerWeir container = new ContainerWeir(player.inventory,
            (WeirPostTileEntity)world.getTileEntity(new net.minecraft.util.math.BlockPos(x, y, z)));
        return new GuiWeir(container);
    }
}
