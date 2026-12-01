package com.alikuxac.machinemetrics.compat;

import com.alikuxac.machinemetrics.compat.mekanism.MekanismBoundingBlockInspector;
import mekanism.common.tile.TileEntityBoundingBlock;
import net.minecraft.core.BlockPos;

public final class MekanismBoundingBlockTest {
    public static void main(String[] args) {
        BlockPos generator = new BlockPos(15, 64, -12);
        BlockPos panel = new BlockPos(15, 67, -12);
        check(generator.equals(MekanismBoundingBlockInspector.mainPosition(new TileEntityBoundingBlock(panel, generator))),
                "a solar panel bounding block must resolve the generator's position");
        check(MekanismBoundingBlockInspector.mainPosition(new TileEntityBoundingBlock(panel, null)) == null,
                "an uninitialized bounding block must not redirect the lookup to itself");
        check(MekanismBoundingBlockInspector.mainPosition(new TileEntityBoundingBlock(panel, panel)) == null,
                "a self-referencing bounding block must leave the buffer unavailable");
        check(BlockPos.ZERO.equals(MekanismBoundingBlockInspector.mainPosition(new TileEntityBoundingBlock(panel, BlockPos.ZERO))),
                "an initialized generator at world origin must remain readable");
        check(MekanismBoundingBlockInspector.mainPosition(new Object()) == null,
                "unrelated block entities must not be redirected");
        check(MekanismBoundingBlockInspector.mainPosition(null) == null,
                "a missing block entity must be safe");
        System.out.println("Mekanism bounding block regression checks passed");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
