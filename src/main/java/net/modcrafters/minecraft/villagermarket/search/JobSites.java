package net.modcrafters.minecraft.villagermarket.search;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.PoiTypeTags;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class JobSites {
    private JobSites() {
    }

    // Zero means village mode. An unclaimed nearer site still takes precedence.
    public static int height(Level level, BlockPos machine) {
        for (int height = 1; height <= 3; height++) {
            if (workstation(level.getBlockState(machine.above(height)))) return height;
        }
        return 0;
    }

    private static boolean workstation(BlockState state) {
        return PoiTypes.forState(state).filter(type -> type.is(PoiTypeTags.ACQUIRABLE_JOB_SITE)).isPresent();
    }
}
