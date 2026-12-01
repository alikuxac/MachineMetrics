package mekanism.common.tile;

import net.minecraft.core.BlockPos;

public final class TileEntityBoundingBlock {
    private final BlockPos worldPosition;
    private final BlockPos mainPos;

    public TileEntityBoundingBlock(BlockPos worldPosition, BlockPos mainPos) {
        this.worldPosition = worldPosition;
        this.mainPos = mainPos;
    }

    public BlockPos getBlockPos() { return worldPosition; }
    public BlockPos getMainPos() { return mainPos == null ? worldPosition : mainPos; }
    public boolean canRedirectFrom(BlockPos pos) { return mainPos != null && !mainPos.equals(pos); }
}
