package carpet_autocraftingtable;

import net.minecraft.recipebook.ServerPlaceRecipe;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.StackedItemContents;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.inventory.RecipeBookType;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.List;

public class AutoCraftingTableContainer extends RecipeBookMenu
        implements ServerPlaceRecipe.CraftingMenuAccess<CraftingRecipe> {
    private static final int INVENTORY_START = 10;
    private static final int HOTBAR_START = 37;
    private final CraftingTableBlockEntity table;
    private final List<Slot> inputs;

    AutoCraftingTableContainer(int id, Inventory inventory, CraftingTableBlockEntity table) {
        super(MenuType.CRAFTING, id);
        this.table = table;
        addSlot(new OutputSlot(table, (ServerPlayer) inventory.player));
        for (int i = 0; i < 9; i++) {
            addSlot(new Slot(table, i + 1, 30 + i % 3 * 18, 17 + i / 3 * 18, Slot.Section.INPUT));
        }
        addStandardInventorySlots(inventory, 8, 84);
        inputs = slots.subList(1, INVENTORY_START);
    }

    @Override
    public RecipeBookType getRecipeBookType() {
        return RecipeBookType.CRAFTING;
    }

    @Override
    @SuppressWarnings("unchecked")
    public PostPlaceAction handlePlacement(boolean all, boolean creative, RecipeHolder<?> recipe,
                                           ServerLevel level, Inventory inventory) {
        if (!(recipe.value() instanceof CraftingRecipe)) return PostPlaceAction.NOTHING;
        return ServerPlaceRecipe.placeRecipe(this, 3, 3, inputs, inputs, inventory,
            (RecipeHolder<CraftingRecipe>) recipe, all, creative);
    }

    @Override
    public void fillCraftSlotsStackedContents(StackedItemContents contents) {
        table.getItems().forEach(contents::accountStack);
    }

    @Override
    public void clearCraftingContent() {
        table.getItems().clear();
        table.setChanged();
    }

    @Override
    public boolean recipeMatches(RecipeHolder<CraftingRecipe> recipe) {
        return recipe.value().matches(CraftingInput.of(3, 3, table.getItems()), table.getLevel());
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.index != 0 && super.canTakeItemForPickAll(stack, slot);
    }

    @Override
    public boolean stillValid(Player player) {
        return AutoCraftingTableSettings.autoCraftingTable && table.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack original = stack.copy();

        if (index == 0) {
            // The output slot returns a copy. Commit only what fit in the player's inventory.
            if (!moveItemStackTo(stack, INVENTORY_START, slots.size(), true)) return ItemStack.EMPTY;
            ItemStack taken = slot.remove(original.getCount() - stack.getCount());
            slot.onTake(player, taken);
            return original;
        }

        if (index < INVENTORY_START) {
            if (!moveItemStackTo(stack, INVENTORY_START, slots.size(), false)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, 1, INVENTORY_START, false)) {
            boolean moved = index < HOTBAR_START
                ? moveItemStackTo(stack, HOTBAR_START, slots.size(), false)
                : moveItemStackTo(stack, INVENTORY_START, HOTBAR_START, false);
            if (!moved) return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }

    private static class OutputSlot extends Slot {
        private final CraftingTableBlockEntity table;
        private final ServerPlayer player;
        private final ResultContainer recipes = new ResultContainer();

        OutputSlot(CraftingTableBlockEntity table, ServerPlayer player) {
            super(table, 0, 124, 35, Section.RESULT);
            this.table = table;
            this.player = player;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public ItemStack getItem() {
            recipes.setRecipeUsed(null);
            ItemStack stored = table.storedOutput();
            if (!stored.isEmpty()) return stored;
            CraftingInput input = CraftingInput.of(3, 3, table.getItems());
            RecipeHolder<CraftingRecipe> recipe = table.findRecipe(input);
            if (recipe == null || !recipes.setRecipeUsed(player, recipe)) return ItemStack.EMPTY;
            return recipe.value().assemble(input);
        }

        @Override
        public ItemStack remove(int amount) {
            if (amount <= 0 || getItem().isEmpty()) return ItemStack.EMPTY;
            if (recipes.getRecipeUsed() != null) {
                recipes.awardUsedRecipes(player, table.getItems());
            }
            ItemStack taken = super.remove(amount);
            taken.onCraftedBy(player, taken.getCount());
            return taken;
        }

        @Override
        protected void onSwapCraft(int amount) {
            // Hotbar swaps bypass Slot.remove.
            remove(amount);
        }
    }
}
