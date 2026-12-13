package com.hwmods.overpressure.mixin;

import java.util.List;

import com.simibubi.create.content.kinetics.saw.TreeCutter;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = TreeCutter.Tree.class, remap = false)
public interface TreeCutterTreeAccessor {
    @Accessor("logs")
    List<BlockPos> overpressure$getLogs();

    @Accessor("leaves")
    List<BlockPos> overpressure$getLeaves();
}
