package org.bedrock2java.e01;

import java.util.HashMap;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.bedrock2java.e01.Ports.*;

class PortsTest {
    @Test void snapshotsHaveValueSemantics() {
        var bytes = new byte[] { 1 };
        var files = new HashMap<String, Bytes>();
        files.put("icon", new Bytes(bytes));
        var snapshot = new Snapshot(files);
        bytes[0] = 2;
        files.clear();
        snapshot.files().get("icon").data()[0] = 3;
        assertEquals(new Bytes(new byte[] {1}), snapshot.files().get("icon"));
        assertThrows(UnsupportedOperationException.class, snapshot.files()::clear);
    }
}
