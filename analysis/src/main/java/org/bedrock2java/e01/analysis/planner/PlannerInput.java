package org.bedrock2java.e01.analysis.planner;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Pattern;
import org.bedrock2java.e01.Ports;
import org.bedrock2java.e01.Ports.Finding;
import org.bedrock2java.e01.bedrock.Asset;
import org.bedrock2java.e01.bedrock.ItemRules;
import org.bedrock2java.e01.bedrock.SourceItem;

/** Defense at the typed seam; syntactic PNG and source parsing stay in bedrock. */
final class PlannerInput {
    private static final String BP = "BP/manifest.json";
    private static final String ATLAS = "RP/textures/item_texture.json";
    private static final Pattern DOS_STEM = Pattern.compile("con|prn|aux|nul|com[1-9]|lpt[1-9]");
    private static final int MAX_PNG_BYTES = 64 * 1024;

    private PlannerInput() {}

    static List<Finding> check(SourceItem source, Asset asset, Ports.Mode mode) {
        var problems = new ArrayList<Finding>();
        var item = source != null && ItemRules.id(source.id()) ? source.id() : "";
        String itemPath = source != null && relativeFile(source.itemPath(), "BP/items/", ".json")
                ? source.itemPath() : "";
        if (mode == null) {
            problems.add(problem("MODE-001", item, itemPath, "", "No se indicó el modo de conversión.",
                    "Elegí el modo STRICT o PERMISSIVE."));
        }
        if (source == null) {
            problems.add(problem("ITEM-001", "", "", "", "Falta el objeto en el modelo de origen.", "Leé primero la definición del objeto de origen."));
            return problems;
        }

        sourceProblems(source, problems, item, itemPath);
        assetProblems(asset, problems, item);
        return problems;
    }

    private static void sourceProblems(SourceItem source, List<Finding> problems, String item, String itemPath) {
        if (itemPath.isEmpty()) {
            problems.add(problem("PATH-001", item, "", "", "La ruta de origen del objeto no es válida.",
                    "Usá una ruta JSON de objeto admitida dentro de BP/items."));
        }
        if (source.pack() == null || source.pack().getMostSignificantBits() == 0
                && source.pack().getLeastSignificantBits() == 0) {
            problems.add(problem("PACK-001", item, BP, "/header/uuid", "Falta el UUID de la cabecera del paquete de comportamiento o es el UUID nulo.",
                    "Indicá un UUID distinto del nulo en la cabecera del paquete de comportamiento."));
        }
        if (item.isEmpty()) {
            problems.add(problem("ITEM-001", "", itemPath, Planner.ID, "Falta el identificador del objeto o su formato no está admitido.",
                    "Usá un espacio de nombres válido y no reservado y un nombre de objeto en minúsculas."));
        }
        if (source.name() == null || source.name().length() > 160 || !ItemRules.display(source.name())) {
            problems.add(problem("ITEM-001", item, itemPath, Planner.NAME, "El nombre visible no cumple los requisitos de texto sin formato.",
                    "Escribí un nombre en texto sin formato: hasta 80 valores escalares Unicode, no solo espacios y sin controles ni códigos de formato."));
        }
        if (source.stack() < 1 || source.stack() > 64) {
            problems.add(problem("ITEM-001", item, itemPath, Planner.STACK, "La cantidad máxima por pila está fuera del intervalo de 1 a 64.",
                    "Indicá una cantidad máxima por pila entera, entre 1 y 64."));
        }
        if (!ItemRules.stem(source.iconKey())) {
            problems.add(problem("ITEM-001", item, itemPath, Planner.ICON, "La clave del icono del objeto no es válida.",
                    "Usá una clave de icono en minúsculas que figure en el atlas de objetos."));
        }
    }

    private static void assetProblems(Asset asset, List<Finding> problems, String item) {
        if (asset == null || !relativeFile(asset.path(), "RP/textures/items/", ".png")) {
            problems.add(problem("TEXTURE-002", item, ATLAS, "/texture_data",
                    "El lector del atlas no proporcionó un icono con una ruta válida.",
                    "Buscá el icono indicado en el atlas y validalo antes de crear el plan."));
            return;
        }
        if (asset.png() == null) {
            problems.add(problem("TEXTURE-002", item, asset.path(), "", "No se recibieron los bytes del icono.",
                    "Proporcioná los bytes del PNG original ya validado."));
            return;
        }
        byte[] png = asset.png().data();
        if (png.length > MAX_PNG_BYTES) {
            problems.add(problem("LIMIT-001", item, asset.path(), "", "El icono supera el límite de entrada de 64 KiB.",
                    "Usá un PNG válido de hasta 64 KiB."));
        } else if (png.length == 0 || !digest(png).equals(asset.sha256())) {
            problems.add(problem("TEXTURE-002", item, asset.path(), "", "El icono está vacío o su huella SHA-256 no coincide con los bytes.",
                    "Validá el icono y conservá sus bytes originales y su huella SHA-256 en minúsculas."));
        }
    }

    private static boolean relativeFile(String file, String prefix, String suffix) {
        if (file == null || file.length() < prefix.length() + suffix.length() + 1
                || file.length() > prefix.length() + suffix.length() + 48
                || !file.startsWith(prefix) || !file.endsWith(suffix)) {
            return false;
        }
        var stem = file.substring(prefix.length(), file.length() - suffix.length());
        return ItemRules.stem(stem) && !DOS_STEM.matcher(stem).matches();
    }

    private static String digest(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("JDK lacks the mandatory SHA-256 algorithm", e);
        }
    }

    private static Finding problem(String code, String item, String source, String pointer,
                                   String cause, String remedy) {
        return new Finding(code, Ports.Severity.ERROR, item, source, pointer, Ports.Fidelity.INVALID,
                cause, "No se puede generar un plan que conserve el contenido del objeto.", "Se rechazó el modelo de entrada sin generar un plan.", remedy);
    }
}
