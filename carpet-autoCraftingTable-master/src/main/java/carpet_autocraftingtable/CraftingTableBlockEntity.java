package carpet_autocraftingtable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.Set;

public class CraftingTableBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer {
    private static final BlockEntityType<CraftingTableBlockEntity> TYPE =
        new BlockEntityType<>(CraftingTableBlockEntity::new, Set.of(Blocks.CRAFTING_TABLE));
    private static final int[] OUTPUT_SLOTS = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9};
    private static final int[] INPUT_SLOTS = {1, 2, 3, 4, 5, 6, 7, 8, 9};
    private static final int[] NO_SLOTS = {};

    private final RecipeManager.CachedCheck<CraftingInput, CraftingRecipe> recipes =
        RecipeManager.createCheck(RecipeType.CRAFTING);
    // Slot zero is a preview until the first item is taken. Only committed output is saved.
    private NonNullList<ItemStack> grid = NonNullList.withSize(9, ItemStack.EMPTY);
    private ItemStack output = ItemStack.EMPTY;

    public static void register() {
        Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, Identifier.fromNamespaceAndPath("carpet", "crafting_table"), TYPE);
    }

    public CraftingTableBlockEntity(BlockPos pos, BlockState state) {
        super(TYPE, pos, state);
    }

    @Override
    protected void saveAdditional(ValueOutput data) {
        super.saveAdditional(data);
        ContainerHelper.saveAllItems(data, grid);
        data.store("Output", ItemStack.OPTIONAL_CODEC, output);
    }

    @Override
    protected void loadAdditional(ValueInput data) {
        super.loadAdditional(data);
        grid.clear();
        ContainerHelper.loadAllItems(data, grid);
        output = data.read("Output", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("container.crafting");
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return new AutoCraftingTableContainer(id, inventory, this);
    }

    @Override
    public int[] getSlotsForFace(Direction direction) {
        if (!AutoCraftingTableSettings.autoCraftingTable) return NO_SLOTS;
        return direction == Direction.DOWN && !getItem(0).isEmpty() ? OUTPUT_SLOTS : INPUT_SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction direction) {
        return canPlaceItem(slot, stack) && getItem(slot).isEmpty();
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction direction) {
        return AutoCraftingTableSettings.autoCraftingTable && (slot != 0 || direction == Direction.DOWN);
    }

    @Override
    public boolean canTakeItem(Container destination, int slot, ItemStack stack) {
        if (slot != 0 || !output.isEmpty()) return true;
        // A hopper rolls back a rejected transfer by restoring the original stack's count.
        // A preview has no backing stack to restore, so check capacity before crafting.
        for (int i = 0; i < destination.getContainerSize(); i++) {
            if (!destination.canPlaceItem(i, stack)) continue;
            ItemStack existing = destination.getItem(i);
            if (existing.isEmpty() || (ItemStack.isSameItemSameComponents(existing, stack)
                    && existing.getCount() < destination.getMaxStackSize(stack))) return true;
        }
        return false;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot > 0 && slot < getContainerSize();
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return grid;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        grid = items;
    }

    @Override
    public int getContainerSize() {
        return 10;
    }

    @Override
    public boolean isEmpty() {
        return output.isEmpty() && super.isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        if (slot != 0) return super.getItem(slot - 1);
        if (!output.isEmpty()) return output;
        CraftingInput input = CraftingInput.of(3, 3, grid);
        RecipeHolder<CraftingRecipe> recipe = findRecipe(input);
        return recipe == null ? ItemStack.EMPTY : recipe.value().assemble(input);
    }

    ItemStack storedOutput() {
        return output.copy();
    }

    RecipeHolder<CraftingRecipe> findRecipe(CraftingInput input) {
        if (input.isEmpty() || !(level instanceof ServerLevel server)) return null;
        return recipes.getRecipeFor(input, server).orElse(null);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (slot != 0) return super.removeItem(slot - 1, amount);
        if (amount <= 0) return ItemStack.EMPTY;
        if (output.isEmpty()) output = craft();
        ItemStack taken = output.split(amount);
        if (!taken.isEmpty()) setChanged();
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        if (slot != 0) return super.removeItemNoUpdate(slot - 1);
        ItemStack taken = output;
        output = ItemStack.EMPTY;
        return taken;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot != 0) {
            super.setItem(slot - 1, stack);
        } else {
            output = stack;
            setChanged();
        }
    }

    @Override
    public void clearContent() {
        grid.clear();
        output = ItemStack.EMPTY;
        setChanged();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        // The default Container drop loop would also drop an uncrafted preview.
        if (level == null) return;
        Containers.dropContents(level, pos, grid);
        Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), output);
    }

    public int comparatorSignal() {
        int filled = 0;
        for (ItemStack stack : grid) {
            if (!stack.isEmpty()) filled++;
        }
        return filled * 15 / 9;
    }

    private ItemStack craft() {
        if (!(level instanceof ServerLevel server)) return ItemStack.EMPTY;
        CraftingInput.Positioned positioned = CraftingInput.ofPositioned(3, 3, grid);
        CraftingInput input = positioned.input();
        RecipeHolder<CraftingRecipe> recipe = findRecipe(input);
        if (recipe == null) return ItemStack.EMPTY;
        ItemStack result = recipe.value().assemble(input);
        if (result.isEmpty()) return ItemStack.EMPTY;
        NonNullList<ItemStack> remainders = recipe.value().getRemainingItems(input);
        // Minecraft trims empty rows and columns from the recipe input.
        for (int i = 0; i < input.size(); i++) {
            int x = positioned.left() + i % input.width();
            int y = positioned.top() + i / input.width();
            int slot = x + 3 * y;
            ItemStack current = grid.get(slot);
            if (!current.isEmpty()) current.shrink(1);
            ItemStack remaining = remainders.get(i);
            if (remaining.isEmpty()) continue;
            if (current.isEmpty()) {
                grid.set(slot, remaining);
            } else if (ItemStack.isSameItemSameComponents(current, remaining)
                    && current.getCount() + remaining.getCount() <= current.getMaxStackSize()) {
                current.grow(remaining.getCount());
            } else {
                Containers.dropItemStack(server, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), remaining);
            }
        }
        return result;
    }
}
