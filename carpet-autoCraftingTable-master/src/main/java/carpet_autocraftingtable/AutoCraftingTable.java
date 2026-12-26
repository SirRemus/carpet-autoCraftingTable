package carpet_autocraftingtable;

import carpet.CarpetExtension;
import carpet.CarpetServer;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.api.ModInitializer;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

public class AutoCraftingTable implements ModInitializer, CarpetExtension {
    @Override
    public void onInitialize() {
        CraftingTableBlockEntity.register();
        CarpetServer.manageExtension(this);
    }

    @Override
    public void onGameStarted() {
        CarpetServer.settingsManager.parseSettingsClass(AutoCraftingTableSettings.class);
    }

    @Override
    public Map<String, String> canHasTranslations(String lang) {
        String path = "/assets/carpet-autocraftingtable/lang/%s.json".formatted(lang);
        try (var stream = AutoCraftingTable.class.getResourceAsStream(path)) {
            if (stream == null) return Map.of();
            var reader = new InputStreamReader(stream, StandardCharsets.UTF_8);
            return new Gson().fromJson(reader, new TypeToken<Map<String, String>>() {});
        } catch (IOException e) {
            return Map.of();
        }
    }
}
