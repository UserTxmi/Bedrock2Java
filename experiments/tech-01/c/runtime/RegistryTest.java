package org.bedrock2java.runtime;

import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.data.registries.VanillaRegistries;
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
        // Fabric defers vanilla registry finalization until mods have initialized.
        // Use the normal public completion phase before constructing an ItemStack.
        BuiltInRegistries.bootStrap();
        // Vanilla 26.3 binds registry data components during data loading, after registration.
        // Resolve the real vanilla lookup and apply the registered definitions, not test values.
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(VanillaRegistries.createWorldLookup())
                .forEach(DataComponentInitializers.PendingComponents::apply);
        Item item = BuiltInRegistries.ITEM.getValue(id);
        assertEquals(id, BuiltInRegistries.ITEM.getKey(item), "no fallback to the default item");
        ItemStack remainder = new ItemStack(item, expected + 1);
        assertEquals(expected, remainder.getMaxStackSize());
        ItemStack first = remainder.split(remainder.getMaxStackSize());
        assertEquals(expected, first.getCount());
        assertEquals(1, remainder.getCount());
        System.out.printf("REGISTRY-PROBE id=%s maxStack=%d split=%d+%d%n",
                id, expected, first.getCount(), remainder.getCount());
    }
}
