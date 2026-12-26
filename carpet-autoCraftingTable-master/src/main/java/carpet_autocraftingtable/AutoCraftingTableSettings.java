package carpet_autocraftingtable;

import carpet.api.settings.Rule;

import static carpet.api.settings.RuleCategory.CREATIVE;

public class AutoCraftingTableSettings {
    @Rule(categories = {CREATIVE, "extras"})
    public static boolean autoCraftingTable = false;
}
