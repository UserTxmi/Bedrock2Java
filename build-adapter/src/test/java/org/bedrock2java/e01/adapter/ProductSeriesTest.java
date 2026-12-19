package org.bedrock2java.e01.adapter;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class ProductSeriesTest {
    @Test void eachOperatorCaseComesFromIndependentTypedVectors() throws Exception {
        var names=ProductSeries.SUBJECTS;
        assertEquals(List.of("ruby","azure","lima","ruby5","lima3"),names);
        for(int i=0;i<names.size();i++){
            var p=ProductSeries.plan(names.get(i));
            assertEquals(List.of(16,8,12,5,3).get(i),p.item().stack());
            assertEquals(List.of("b2j_test:ruby","b2j_test:azure","b2j_demo:lima",
                    "b2j_test:ruby","b2j_demo:lima").get(i),p.item().id());
        }
        assertThrows(IllegalArgumentException.class,()->ProductSeries.plan("unknown"));
    }
    @Test void cacheLabelsRequireMatchingInitialState(@TempDir Path cache) throws Exception {
        var catalog=ArtifactCatalog.bundled();
        ProductSeries.checkStartingCache(cache,ProductSeries.Mode.COLD,catalog);
        for(var mode:List.of(ProductSeries.Mode.WARM,ProductSeries.Mode.OFFLINE))
            assertThrows(java.io.IOException.class,()->ProductSeries.checkStartingCache(cache,mode,catalog));
        Files.createDirectory(cache.resolve("e01-objects-"+catalog.fingerprint()));
        assertThrows(java.io.IOException.class,()->ProductSeries.checkStartingCache(cache,ProductSeries.Mode.COLD,catalog));
        for(var mode:List.of(ProductSeries.Mode.WARM,ProductSeries.Mode.OFFLINE))
            ProductSeries.checkStartingCache(cache,mode,catalog); // Initial state label only; Backend rehashes bytes.
    }
}
