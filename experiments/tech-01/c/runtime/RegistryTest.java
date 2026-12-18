package org.bedrock2java.runtime;

import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** A headless unit probe with real game classes. It never launches a game or opens a world. */
public final class RegistryTest {
    @Test
    void productionEntrypointRegistersExpectedItemAndStackLimit() {
        Identifier id = Identifier.parse(System.getProperty("probe.id"));
        int expected = Integer.parseInt(System.getProperty("probe.stack"));
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        assertFalse(BuiltInRegistries.ITEM.containsKey(id), "item must not already exist");
        List<EntrypointContainer<ModInitializer>> entries = FabricLoader.getInstance()
                .getEntrypointContainers("main", ModInitializer.class).stream()
                .filter(entry -> entry.getProvider().getMetadata().getId().equals("b2j_probe")).toList();
        assertEquals(1, entries.size(), "exactly one common initializer for the real probe mod");
        entries.getFirst().getEntrypoint().onInitialize();
        assertTrue(BuiltInRegistries.ITEM.containsKey(id), "entrypoint did not register item");
        Item item = BuiltInRegistries.ITEM.getValue(id);
        assertEquals(id, BuiltInRegistries.ITEM.getKey(item), "no fallback to the default item");
        assertEquals(expected, new ItemStack(item).getMaxStackSize());
        System.out.printf("REGISTRY-PROBE id=%s maxStack=%d%n", id, expected);
    }
}
