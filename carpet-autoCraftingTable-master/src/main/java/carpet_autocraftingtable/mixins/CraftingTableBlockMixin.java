package carpet_autocraftingtable.mixins;

import carpet_autocraftingtable.AutoCraftingTableSettings;
import carpet_autocraftingtable.CraftingTableBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CraftingTableBlock.class)
public abstract class CraftingTableBlockMixin extends Block implements EntityBlock {
    protected CraftingTableBlockMixin(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return AutoCraftingTableSettings.autoCraftingTable && state.is(Blocks.CRAFTING_TABLE)
            ? new CraftingTableBlockEntity(pos, state) : null;
    }

    @Inject(method = "getMenuProvider", at = @At("HEAD"), cancellable = true)
    private void openTable(BlockState state, Level level, BlockPos pos, CallbackInfoReturnable<MenuProvider> cir) {
        if (AutoCraftingTableSettings.autoCraftingTable && !level.isClientSide()
                && level.getBlockEntity(pos) instanceof CraftingTableBlockEntity table) {
            cir.setReturnValue(table);
        }
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return AutoCraftingTableSettings.autoCraftingTable && state.is(Blocks.CRAFTING_TABLE);
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return hasAnalogOutputSignal(state) && level.getBlockEntity(pos) instanceof CraftingTableBlockEntity table
            ? table.comparatorSignal() : 0;
    }
}
