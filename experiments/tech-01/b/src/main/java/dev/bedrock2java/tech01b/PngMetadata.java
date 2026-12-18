package dev.bedrock2java.tech01b;

import java.nio.ByteBuffer;
import java.util.HashSet;
import java.util.Set;

/**
 * Fail-closed subset of pre-IDAT critical/ancillary metadata. An ImageIO pixel decode alone can ignore invalid
 * metadata. Keep the supported values explicit rather than strip or silently repair the original bytes.
 * See W3C PNG 3, sections 5.6, 11.2 and 11.3.
 */
final class PngMetadata {
    private static final int[] SRGB_CHROMATICITIES = {31270, 32900, 64000, 33000, 30000, 60000, 15000, 6000};
    private static final int SRGB_GAMMA = 45455;
    private final int depth;
    private final int color;
    private final Set<String> seen = new HashSet<>();
    private int paletteEntries;
    private int gamma;

    PngMetadata(byte[] raw) {
        depth = Byte.toUnsignedInt(raw[24]);
        color = Byte.toUnsignedInt(raw[25]);
    }

    boolean canStartPixels() {
        return color != 3 || paletteEntries > 0;
    }

    private boolean palette(int size) {
        if (color != 2 && color != 3 && color != 6) return false;
        if (size == 0 || size % 3 != 0 || size > 3 * 256 || seen.contains("bKGD") || seen.contains("tRNS")) {
            return false;
        }
        paletteEntries = size / 3;
        // A full indexed palette makes every unpacked sample a valid index, including Adam7 input.
        return color != 3 || depth <= 8 && paletteEntries == (1 << depth);
    }

    private boolean sampleValues(ByteBuffer buf, int pos, int size, int count) {
        if (size != 2 * count || depth > 16) return false;
        for (int i = 0; i < count; i++) {
            if (Short.toUnsignedInt(buf.getShort(pos + 2 * i)) >= (1 << depth)) return false;
        }
        return true;
    }

    private boolean transparency(ByteBuffer buf, int pos, int size) {
        return switch (color) {
            case 0 -> sampleValues(buf, pos, size, 1);
            case 2 -> sampleValues(buf, pos, size, 3);
            case 3 -> size > 0 && size <= paletteEntries;
            default -> false;
        };
    }

    private boolean background(ByteBuffer buf, int pos, int size) {
        return switch (color) {
            case 0, 4 -> sampleValues(buf, pos, size, 1);
            case 2, 6 -> sampleValues(buf, pos, size, 3);
            case 3 -> size == 1 && Byte.toUnsignedInt(buf.get(pos)) < paletteEntries;
            default -> false;
        };
    }

    private boolean chromaticities(ByteBuffer buf, int pos, int size) {
        if (paletteEntries != 0 || size != 32) return false;
        for (int value : SRGB_CHROMATICITIES) {
            if (buf.getInt(pos) != value) return false;
            pos += Integer.BYTES;
        }
        return true; // Only the known standard sRGB values are supported in this experiment.
    }

    boolean accept(String type, ByteBuffer buf, int pos, int size) {
        if (!seen.add(type)) return false;
        return switch (type) {
            case "PLTE" -> palette(size);
            case "tRNS" -> transparency(buf, pos, size);
            case "bKGD" -> background(buf, pos, size);
            case "cHRM" -> chromaticities(buf, pos, size);
            case "gAMA" -> paletteEntries == 0 && size == 4 && (gamma = buf.getInt(pos)) > 0
                    && (!seen.contains("sRGB") || gamma == SRGB_GAMMA);
            case "sRGB" -> paletteEntries == 0 && size == 1 && Byte.toUnsignedInt(buf.get(pos)) <= 3
                    && (gamma == 0 || gamma == SRGB_GAMMA);
            case "pHYs" -> size == 9 && buf.getInt(pos) > 0 && buf.getInt(pos + 4) > 0
                    && Byte.toUnsignedInt(buf.get(pos + 8)) <= 1;
            default -> false;
        };
    }
}
