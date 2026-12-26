package carpet_autocraftingtable;

import carpet.CarpetServer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;

import java.util.List;

public class CraftingTableTest {
    @GameTest
    public void automation(GameTestHelper test) {
        var level = test.getLevel();
        var pos = new BlockPos(1, 2, 1);
        var absolute = test.absolutePos(pos);
        test.assertTrue(CarpetServer.settingsManager.getCarpetRule("autoCraftingTable") != null, "Missing Carpet rule");
        boolean previous = AutoCraftingTableSettings.autoCraftingTable;
        try {
            AutoCraftingTableSettings.autoCraftingTable = false;
            test.setBlock(pos, Blocks.CRAFTING_TABLE);
            test.assertTrue(level.getBlockEntity(absolute) == null, "Disabled table created an inventory");

            AutoCraftingTableSettings.autoCraftingTable = true;
            test.setBlock(pos.below(), Blocks.HOPPER);
            var hopper = test.getBlockEntity(pos.below(), HopperBlockEntity.class);
            var table = test.getBlockEntity(pos, CraftingTableBlockEntity.class);
            var state = test.getBlockState(pos);
            test.assertTrue(state.getMenuProvider(level, absolute) == table, "Menu provider");
            table.setItem(9, new ItemStack(Items.OAK_LOG, 2));
            test.assertTrue(state.getAnalogOutputSignal(level, absolute, Direction.NORTH) == 1, "Comparator signal");
            test.assertTrue(table.getItem(0).getCount() == 4 && table.getItem(9).getCount() == 2, "Preview changed input");
            test.assertTrue(HopperBlockEntity.suckInItems(level, hopper), "Failed hopper extraction");
            test.assertTrue(hopper.countItem(Items.OAK_PLANKS) == 1 && table.getItem(9).getCount() == 1, "Hopper batch");

            var saved = table.saveWithFullMetadata(level.registryAccess());
            var loaded = (CraftingTableBlockEntity) BlockEntity.loadStatic(absolute, state, saved, level.registryAccess());
            test.assertTrue(loaded != null && loaded.getItem(0).getCount() == 3
                && loaded.getItem(9).getCount() == 1, "Stored inputs and partial output");

            // Recipe unlocks need a player with a live test connection.
            @SuppressWarnings("removal")
            ServerPlayer player = test.makeMockServerPlayerInLevel();
            player.snapTo(absolute.above(), 0, 0);
            player.openMenu(table);
            var menu = player.containerMenu;
            test.assertTrue(menu instanceof AutoCraftingTableContainer && menu.stillValid(player), "Open table");
            menu.quickMoveStack(player, 0);
            test.assertTrue(player.getInventory().countItem(Items.OAK_PLANKS) == 3
                && table.getItem(9).getCount() == 1, "Shift-click consumed a second batch");
            menu.quickMoveStack(player, 0);
            test.assertTrue(player.getInventory().countItem(Items.OAK_PLANKS) == 7 && table.isEmpty(), "Shift-click result");

            table.setItem(6, new ItemStack(Items.OAK_PLANKS));
            table.setItem(9, new ItemStack(Items.OAK_PLANKS));

            test.assertTrue(menu.getSlot(0).getItem().is(Items.STICK), "Offset stick recipe");
            menu.clicked(0, 0, ContainerInput.SWAP, player);
            test.assertTrue(player.getInventory().countItem(Items.STICK) == 4, "Hotbar result " + player.getInventory().getItem(0));
            test.assertTrue(table.isEmpty(), "Hotbar inputs " + table.getItems());

            table.setItem(5, new ItemStack(Items.OAK_LOG));
            menu.clicked(0, 0, ContainerInput.PICKUP, player);
            test.assertTrue(menu.getCarried().getCount() == 4 && table.isEmpty(), "Craft onto cursor");
            menu.setCarried(ItemStack.EMPTY);
            table.setItem(5, new ItemStack(Items.OAK_LOG));
            player.closeContainer();
            test.setBlock(pos, Blocks.AIR);
            test.assertItemEntityPresent(Items.OAK_LOG, pos, 2);
            test.assertItemEntityNotPresent(Items.OAK_PLANKS, pos, 2);
        } finally {
            AutoCraftingTableSettings.autoCraftingTable = previous;
        }
        test.succeed();
    }

    @GameTest
    public void remainders(GameTestHelper test) {
        boolean previous = AutoCraftingTableSettings.autoCraftingTable;
        try {
            AutoCraftingTableSettings.autoCraftingTable = true;
            var pos = new BlockPos(1, 1, 1);
            test.setBlock(pos, Blocks.CRAFTING_TABLE);
            var table = test.getBlockEntity(pos, CraftingTableBlockEntity.class);
            var ingredients = List.of(Items.MILK_BUCKET, Items.MILK_BUCKET, Items.MILK_BUCKET,
                Items.SUGAR, Items.EGG, Items.SUGAR, Items.WHEAT, Items.WHEAT, Items.WHEAT);
            for (var item : ingredients) {
                var left = HopperBlockEntity.addItem(null, table, new ItemStack(item), Direction.UP);
                test.assertTrue(left.isEmpty(), "Hopper insertion");
            }
            test.assertTrue(table.comparatorSignal() == 15, "Full table");
            test.assertTrue(table.removeItem(0, 1).is(Items.CAKE), "Cake result");
            for (int i = 1; i <= 3; i++) {
                test.assertTrue(table.getItem(i).is(Items.BUCKET), "Missing bucket");
            }
            test.assertTrue(table.comparatorSignal() == 5, "Remaining buckets");
        } finally {
            AutoCraftingTableSettings.autoCraftingTable = previous;
        }
        test.succeed();
    }
}
