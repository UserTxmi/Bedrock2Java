package org.bedrock2java.e01.bedrock;

import java.util.HashMap;
import org.bedrock2java.e01.Vectors;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ReaderPublicCauseTest {
    @Test void missingJsonAtReaderBoundary() {
        var p=assertThrows(InputProblem.class,()->StrictJson.parse(null,"BP/manifest.json"));
        assertEquals("JSON-001",p.code());
        assertEquals("Falta el archivo JSON requerido.",p.getMessage());
    }
    @Test void oversizedJsonAtReaderBoundary() {
        var p=assertThrows(InputProblem.class,()->StrictJson.parse(new byte[65_537],"BP/manifest.json"));
        assertEquals("LIMIT-001",p.code());
        assertEquals("El archivo JSON supera el límite de 64 KiB por archivo.",p.getMessage());
    }
    @Test void invalidFilenameAtReaderBoundary() throws Exception {
        var files=new HashMap<String,byte[]>();
        Vectors.input("lima").files().forEach((k,v)->files.put(k,v.data()));
        files.put("BP/items/UPPER.json",files.remove("BP/items/lima.json"));
        var p=assertThrows(InputProblem.class,()->SourceReader.read(files));
        assertEquals("PATH-001",p.code()); assertEquals("BP/items/UPPER.json",p.source());
        assertEquals("El nombre del archivo del objeto no está admitido.",p.getMessage());
    }
}
