package com.simibubi.create.content.kinetics.base;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

// Test fixture for the cached network totals in Create 6.0.10.
public class KineticBlockEntity extends BlockEntity {
    protected float capacity;
    protected float stress;
    private final float speed;
    private final float localStress;
    private final float localCapacity;
    private boolean overStressed;
    public int networkLookups;

    public KineticBlockEntity(BlockPos pos, float speed, float localStress, float localCapacity) {
        super(BlockEntityType.SIGN, pos, Blocks.OAK_SIGN.defaultBlockState());
        this.speed = speed;
        this.localStress = localStress;
        this.localCapacity = localCapacity;
    }

    public void updateFromNetwork(float capacity, float stress, int size) {
        this.capacity = capacity;
        this.stress = stress;
        this.overStressed = stress > capacity;
    }

    public float getSpeed() { return overStressed ? 0f : speed; }
    public float calculateStressApplied() { return localStress; }
    public float calculateAddedStressCapacity() { return localCapacity; }
    public boolean isOverStressed() { return overStressed; }

    public Object getOrCreateNetwork() {
        networkLookups++;
        return null;
    }
}
