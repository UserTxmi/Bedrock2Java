package org.bedrock2java.e01.adapter;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.net.ConnectException;
import java.net.UnknownHostException;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Stream;
import javax.net.ssl.SSLException;
import org.bedrock2java.e01.Ports.Failed;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

/** Local C output-boundary tests; no host probe, compiler, network, external report or game. */
class SpanishFailureCatalogTest {
    private static final String PRIVATE = "not-public-es1";
    private static final String RETRIEVAL_REMEDY =
            "Check the fixed release source and your anonymous HTTPS route.";

    private record Case(String label, BuildStop stop, String code, String reason, String remedy) {}

    @TestFactory Stream<DynamicTest> closedOperationalDiagnostics() throws Exception {
        BuildStop spent = assertThrows(BuildStop.class, () -> new Budget(Duration.ZERO).check());
        return Stream.of(
                new Case("host", BuildStop.host(), "HOST-001", "aislamiento|conten", "linux|anfitrion|entorno"),
                new Case("budget", spent, "LIMIT-001", "limit|presupuesto", "revis|comprob|verif|reduc"),
                new Case("path", PrivatePaths.path(), "PATH-001", "directorio|ruta|carpeta", "separad|distint|independient|diferent"),
                new Case("build", BuildStop.build(), "BUILD-001", "compil|constru|gener", "revis|comprob|verif"),
                new Case("inspection", FabricBackend.jarStop(), "JAR-001", "jar|artefacto|inventario", "revis|verif|inspeccion|regener|comprob"),
                new Case("missing or invalid", BuildStop.cache(), "CACHE-001", "falta|ausen|inval|no.{0,10}valid", "integri|verif|comprob"),
                new Case("retrieval", BuildStop.download(), "CACHE-001", "descarg|obten|recuper", "oficial|fuente"),
                new Case("incomplete catalog", BuildStop.incompleteCatalog(), "CACHE-001", "incomplet|no.{0,12}complet|faltan|no cubre tod", "catalog|dependencia"),
                new Case("unqualified control", BuildStop.unqualified(), "CACHE-001", "control", "control|calific|autoriz|valid"))
                .map(c -> DynamicTest.dynamicTest(c.label(), () -> {
                    Failed f = c.stop().failed(true);
                    check(f, c.code(), true, c.reason(), c.remedy());
                    assertFalse(c.stop().failed(false).generated());
                }));
    }

    @Test void cacheFailuresHaveDifferentPublicCausesUnderTheSameCode() {
        var reasons = new HashSet<String>();
        for (var stop : List.of(BuildStop.cache(), BuildStop.download(), BuildStop.incompleteCatalog(),
                BuildStop.unqualified())) {
            var f = stop.failed(true);
            assertEquals("CACHE-001", f.code());
            assertTrue(reasons.add(f.reason()), "Different operational causes must not collapse to the same reason");
        }
    }

    @TestFactory Stream<DynamicTest> protectedTransportSignalsAreClosedAndSanitized() throws Exception {
        // Exercise the frozen producer's category selection on inert Throwable objects, never fetch or connect.
        var kind = OfficialTransport.class.getDeclaredMethod("kind", Throwable.class);
        kind.setAccessible(true);
        var refused = Class.forName(OfficialTransport.class.getName() + "$Refused").getDeclaredConstructor();
        refused.setAccessible(true);
        record Example(Throwable error, String category, String concept) {}
        return Stream.of(new Example(new SSLException(PRIVATE), "TLS", "tls|certific|conexion segura"),
                new Example(new HttpTimeoutException(PRIVATE), "timeout", "tiempo|plazo|espera"),
                new Example((Throwable) refused.newInstance(), "status or length", "estado|respuesta|longitud|tamano"),
                new Example(new ConnectException(PRIVATE), "connection", "conex|conect"),
                new Example(new UnknownHostException(PRIVATE), "connection", "conex|conect"),
                new Example(new IOException(PRIVATE), "transport or size", "transfer|transporte|tamano"))
                .map(e -> DynamicTest.dynamicTest(e.error().getClass().getSimpleName(), () -> {
                    var selected = (String) kind.invoke(null, new java.util.concurrent.ExecutionException(e.error()));
                    assertEquals(e.category(), selected);
                    var actual = new BuildStop("CACHE-001",
                            "Official retrieval failed for not-public-es1 (" + selected + ").",
                            RETRIEVAL_REMEDY).failed(true);
                    check(actual, "CACHE-001", true, e.concept(), "fuente|oficial|descarg|conex|certific|prepar|plazo|integridad");
                }));
    }

    @Test void unrecognizedInternalTextDoesNotBecomeAReportOrMasqueradeAsACacheMiss() {
        var unknown = new BuildStop("CACHE-001", PRIVATE + ": local tool details", PRIVATE).failed(false);
        SpanishFailureText.safe(unknown);
        assertEquals("CACHE-001", unknown.code());
        assertFalse(unknown.generated());
        assertNotEquals(BuildStop.cache().failed(false).reason(), unknown.reason());
    }

    @Test void arbitraryInternalCodeAndForgedSuffixAreNotPublished() {
        var unknownCode = new BuildStop(PRIVATE, PRIVATE, PRIVATE).failed(false);
        SpanishFailureText.safe(unknownCode);
        assertEquals("BUILD-001", unknownCode.code());
        assertFalse(unknownCode.generated());

        // A text that merely ends in a recognized word must not acquire its diagnosis.
        var falseSuffix = new BuildStop("CACHE-001", PRIVATE + " (TLS).", RETRIEVAL_REMEDY).failed(true);
        SpanishFailureText.safe(falseSuffix);
        assertEquals("CACHE-001", falseSuffix.code());
        assertFalse(SpanishFailureText.fold(falseSuffix.reason()).contains("tls"));
        assertTrue(falseSuffix.generated());
    }

    private static void check(Failed f, String code, boolean generated, String reason, String remedy) {
        assertEquals(code, f.code());
        assertEquals(generated, f.generated());
        SpanishFailureText.safe(f);
        SpanishFailureText.words(f.reason(), reason);
        SpanishFailureText.words(f.remedy(), remedy);
    }
}
