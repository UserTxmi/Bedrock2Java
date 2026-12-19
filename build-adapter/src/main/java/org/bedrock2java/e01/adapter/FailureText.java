package org.bedrock2java.e01.adapter;

import java.util.regex.Pattern;
import org.bedrock2java.e01.Ports.Failed;

/** Public Spanish copy at the C port. Codes are stable; this wording is not a machine interface. */
enum FailureText {
    PLAN("PLAN-001", "El plan de conversión no es válido.",
            "Revisá los datos del plan y conservá su icono original."),
    HOST("HOST-001", "El entorno no admite el aislamiento necesario para compilar.",
            "Usá un equipo Linux autorizado que permita aislar usuarios, procesos, montajes y red."),
    PATH("PATH-001", "Las carpetas de trabajo y caché no son seguras o se superponen.",
            "Usá dos carpetas privadas y separadas, sin enlaces simbólicos."),
    OUTPUT("OUTPUT-001", "La carpeta de trabajo no está vacía.",
            "Elegí otra carpeta privada y vacía para no sobrescribir archivos."),
    CACHE("CACHE-001", "Falta la caché verificada o no es válida.",
            "Comprobá la integridad de la caché privada y las versiones fijadas."),
    DOWNLOAD("CACHE-001", "No se pudo obtener y verificar una dependencia oficial.",
            "Comprobá el acceso a la fuente oficial durante la preparación con red."),
    CATALOG("CACHE-001", "El catálogo verificado no cubre todos los insumos que necesita Loom.",
            "Usá una versión con un catálogo completo y una preparación sin red revisada."),
    CONTROL("CACHE-001", "Se prepararon los originales, pero el control aislado de Loom no está calificado.",
            "Validá el control de la receta fijada en un equipo autorizado antes de habilitar la compilación."),
    LIMIT("LIMIT-001", "La operación superó un límite de tiempo o de recursos.",
            "Revisá el proyecto y los límites de tiempo y recursos en un equipo autorizado."),
    BUILD("BUILD-001", "La compilación aislada no produjo el archivo esperado.",
            "Revisá las versiones fijadas, el catálogo de dependencias y la configuración de compilación."),
    JAR("JAR-001", "El JAR de producción o su inventario no coincide con lo esperado.",
            "Comprobá el resultado de la compilación privada y volvé a generar el proyecto limpio."),
    TLS("CACHE-001", "No se pudo establecer una conexión segura con la fuente oficial.",
            "Comprobá los certificados de confianza del sistema para la preparación con red."),
    TIMEOUT("CACHE-001", "La fuente oficial no respondió dentro del plazo de descarga.",
            "Comprobá su disponibilidad antes de reintentar la descarga."),
    RESPONSE("CACHE-001", "La fuente oficial devolvió una respuesta o una longitud no válida.",
            "Comprobá que la dependencia oficial corresponda a la versión y al tamaño fijados."),
    CONNECTION("CACHE-001", "No se pudo establecer la conexión con la fuente oficial.",
            "Comprobá el acceso a la fuente durante la preparación con red."),
    TRANSFER("CACHE-001", "La transferencia falló o la dependencia superó el tamaño permitido.",
            "Verificá la transferencia y el tamaño fijado para esa dependencia oficial."),
    OTHER("BUILD-001", "La operación no pudo completarse y no se identificó la causa.",
            "Conservá el código del diagnóstico y solicitá una revisión.");

    final String code;
    final String reason;
    final String remedy;

    FailureText(String code, String reason, String remedy) {
        this.code = code;
        this.reason = reason;
        this.remedy = remedy;
    }

    Failed failed(boolean generated) {
        return new Failed(code, reason, remedy, generated);
    }

    // PrivatePaths and OfficialTransport are immutable inputs to the qualified D132 recipe.
    // Recognize only their exact, reviewed forms. The bounded ID is never returned or logged.
    private static final Pattern RETRIEVAL = Pattern.compile(
            "Official retrieval failed for [a-z][a-z0-9-]{0,63} \\((TLS|timeout|status or length|connection|transport or size)\\)\\.");

    static FailureText fromFrozenProducer(String code, String reason, String remedy) {
        if ("PATH-001".equals(code) && "Unsafe or overlapping private build directories.".equals(reason)
                && "Provide distinct owner-only directories without symlinks.".equals(remedy)) return PATH;
        if ("OUTPUT-001".equals(code) && "Work root is occupied.".equals(reason)
                && "Supply a new private empty work root.".equals(remedy)) return OUTPUT;
        if (!"CACHE-001".equals(code) || reason == null || reason.length() > 128
                || !"Check the fixed release source and your anonymous HTTPS route.".equals(remedy)) return OTHER;
        var match = RETRIEVAL.matcher(reason);
        if (!match.matches()) return OTHER;
        return switch (match.group(1)) {
            case "TLS" -> TLS;
            case "timeout" -> TIMEOUT;
            case "status or length" -> RESPONSE;
            case "connection" -> CONNECTION;
            case "transport or size" -> TRANSFER;
            default -> OTHER;
        };
    }

    static String reviewedCodeOrDefault(String code) {
        for (var text : values()) if (text.code.equals(code)) return text.code;
        return OTHER.code;
    }
}
