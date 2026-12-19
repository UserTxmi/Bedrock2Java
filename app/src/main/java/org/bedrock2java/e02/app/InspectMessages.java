package org.bedrock2java.e02.app;

import java.io.PrintStream;

/** Never interpolate provider text, an operator path, an exception or a system message. */
final class InspectMessages {
    private InspectMessages() {}

    static int usage(PrintStream err) {
        err.println("Uso: bedrock2java inspect --input ORIGEN --output NUEVO");
        return 64;
    }

    static int failure(String raw, PrintStream err) {
        String code = raw == null ? "" : raw;
        String remedy = switch (code) {
            case "PATH-001" -> "Revisá nombres, alias, enlaces y separación de las carpetas.";
            case "ARCHIVE-001" -> "Revisá el formato y la integridad del archivo comprimido.";
            case "LIMIT-001" -> "Revisá el tamaño, la cantidad de archivos y el tiempo de inspección.";
            case "PACK-001" -> "Revisá la estructura y los manifiestos de los paquetes.";
            case "JSON-001" -> "Revisá la sintaxis del documento del paquete.";
            case "HOST-001" -> "Usá un entorno y almacenamiento compatibles; no omitas los controles.";
            case "OUTPUT-001" -> "Elegí un destino nuevo; la salida existente se conserva.";
            case "IO-001" -> "Comprobá la disponibilidad de la entrada y del destino.";
            case "PROVIDER-001" -> "Comprobá que la instalación tenga un proveedor de cada servicio de inspección.";
            case "CANCELLED" -> "La inspección se interrumpió.";
            default -> { code = "CONTRACT-001"; yield "Verificá las versiones de los componentes de inspección."; }
        };
        err.println("Bedrock2Java: " + code + ". " + remedy);
        return switch (code) {
            case "PATH-001", "ARCHIVE-001", "LIMIT-001", "JSON-001", "PACK-001" -> 2;
            case "CANCELLED" -> 130;
            default -> 1;
        };
    }
}
