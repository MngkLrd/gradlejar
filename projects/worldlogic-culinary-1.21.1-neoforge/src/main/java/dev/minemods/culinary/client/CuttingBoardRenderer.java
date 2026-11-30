package dev.minemods.culinary.client;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.minemods.culinary.blockentity.CuttingBoardBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public final class CuttingBoardRenderer implements BlockEntityRenderer<CuttingBoardBlockEntity> {
    private final ItemRenderer itemRenderer;
    public CuttingBoardRenderer(BlockEntityRendererProvider.Context context) { itemRenderer = context.getItemRenderer(); }
    @Override public void render(CuttingBoardBlockEntity board, float partialTick, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        ItemStack item = board.getItem(0);
        if (item.isEmpty() || board.getLevel() == null) return;
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.22D, 0.5D);
        poseStack.scale(0.42F, 0.42F, 0.42F);
        itemRenderer.renderStatic(item, ItemDisplayContext.FIXED, packedLight, packedOverlay,
                poseStack, buffer, board.getLevel(), 0);
        poseStack.popPose();
    }
}
