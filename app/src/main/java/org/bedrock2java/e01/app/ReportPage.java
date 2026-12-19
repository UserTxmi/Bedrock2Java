package org.bedrock2java.e01.app;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;
import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;

/** Dynamic text is never placed in a tag, an attribute, a URL or a script context. */
final class ReportPage {
    private ReportPage() {}
    private record Line(String label, String value) {}
    private static final List<String> FIELDS = List.of("code", "severity", "item", "source", "property",
            "fidelity", "cause", "impact", "action", "remedy");
    private static final List<String> LABELS = List.of("Código", "Gravedad", "Identificador", "Origen",
            "Propiedad", "Fidelidad", "Causa", "Impacto", "Acción", "Remedio");

    private static List<Line> summary(JsonNode m) {
        List<Line> lines = new ArrayList<>();
        String status = m.path("status").asText();
        lines.add(new Line("Estado", status + " · " + switch (status) {
            case "SUCCESS" -> "Conversión completada.";
            case "PARTIAL" -> "Conversión parcial con pérdidas.";
            case "REJECTED" -> "Entrada rechazada. No se llamó al generador.";
            default -> "Fallo operativo. No se publicó el resultado.";
        }));
        lines.add(new Line("Modo", m.path("mode").asText()));
        if (m.has("code")) {
            String code = m.path("code").asText();
            lines.add(new Line("Diagnóstico", code));
            lines.add(new Line("Próximo paso", m.path("guidance").asText()));
        }
        lines.add(new Line("Comando con rutas de ejemplo", m.path("command").asText()));
        StringBuilder e = new StringBuilder();
        for (JsonNode v : m.path("evidence")) { if (!e.isEmpty()) e.append(", "); e.append(v.asText()); }
        lines.add(new Line("Evidencia alcanzada", e.isEmpty() ? "Ninguna." : e.toString()));
        lines.add(new Line("Límite de evidencia", "No se ejecutó el juego ni se verificó el resultado manualmente."));
        lines.add(new Line("JAR", m.path("jar").isTextual() ? m.path("jar").asText() : "No disponible."));
        lines.add(new Line("Dependencias", "Para recompilar, consultá project/README.md si se publicó. "
            + "Usá las versiones fijadas y comprobá sus huellas. No se aceptan licencias en tu nombre. "
            + "El modo sin conexión requiere una caché verificada y previamente preparada."));
        return lines;
    }

    private static List<Line> details(JsonNode f, String phase, boolean offline) {
        List<Line> lines = new ArrayList<>();
        if ("LOSS-001".equals(f.path("code").asText()) && "PARTIAL".equals(f.path("fidelity").asText())) {
            lines.add(new Line("Pérdida", "El brillo del objeto no se conserva."));
        }
        for (int i = 0; i < FIELDS.size(); i++) {
            String value = f.path(FIELDS.get(i)).asText();
            lines.add(new Line(LABELS.get(i), value.isEmpty() ? "No indicado." : value));
        }
        if ("WARNING".equals(f.path("severity").asText()) || "ERROR".equals(f.path("severity").asText()) ||
                "FATAL".equals(f.path("severity").asText())) {
            lines.add(new Line("Orientación", advice(f.path("code").asText(), phase, offline)));
        }
        return lines;
    }

    /** Human guidance is in Spanish even if an injected provider supplies its diagnostic in another language. */
    static String advice(String code, String phase, boolean offline) {
        return switch (code) {
            case "TEXTURE-001" -> "Restaurá el PNG referenciado y comprobá que el atlas apunte a ese archivo.";
            case "TEXTURE-002" -> "Revisá el formato y la integridad del PNG según el perfil de entrada.";
            case "LOSS-001" -> "Si necesitás conservar el brillo, no uses la conversión parcial.";
            case "CACHE-001" -> offline
                    ? "Con --offline, comprobá que la caché privada sea legible, íntegra y contenga las versiones fijadas. "
                        + "Si falta una dependencia, preparala por un medio autorizado y verificá su huella antes de reintentar."
                    : "Sin --offline, revisá los permisos y la integridad de la caché privada; verificá las versiones fijadas "
                        + "y el acceso al repositorio aprobado. Reconectar por sí solo no corrige una caché inválida.";
            case "OUTPUT-001" -> "Elegí otro destino nuevo; no borres ni reemplaces la salida anterior.";
            case "PATH-001" -> "Revisá los nombres y las extensiones de archivo permitidas (.json y .png). "
                    + "Comprobá si hay archivos o directorios inesperados o enlaces, y si la entrada y la salida están en directorios separados.";
            case "HOST-001" -> "Comprobá las capacidades del host y usá directorios compatibles. No omitas los controles.";
            case "BUILD-001" -> "Falló la compilación. Revisá la configuración y las dependencias fijadas antes de reintentar.";
            case "JAR-001" -> "No se pudo verificar el recibo o sus archivos. Comprobá la estructura y las huellas antes de reintentar.";
            case "LIMIT-001" -> switch (phase) {
                case "ANALYSIS" -> "Se alcanzó un límite durante el análisis o la captura de entrada. Revisá el tiempo, el tamaño y la cantidad y profundidad de archivos.";
                case "BUILD" -> "Se alcanzó un límite durante la compilación. Revisá el tiempo y los recursos de construcción.";
                case "VERIFICATION" -> "Se alcanzó un límite durante la verificación de la salida. Revisá el tamaño, la cantidad de archivos y el tiempo de inspección.";
                default -> "Se alcanzó un límite de recursos. Revisá en qué etapa se detuvo la conversión.";
            };
            case "IO-001" -> "No se completó una operación de entrada o salida. Comprobá el almacenamiento y los permisos del directorio privado.";
            case "PROVIDER-001" -> "Comprobá que la instalación de confianza contenga un único proveedor de análisis y uno de compilación.";
            case "CANCELLED" -> "Cuando quieras reintentar, elegí un destino nuevo.";
            default -> "Revisá el diagnóstico y la propiedad señalada antes de reintentar.";
        };
    }

    static String html(JsonNode m) throws IOException {
        StringWriter out = new StringWriter();
        try {
            XMLStreamWriter x = XMLOutputFactory.newDefaultFactory().createXMLStreamWriter(out);
            x.writeStartElement("html"); x.writeAttribute("lang", "es"); x.writeStartElement("head");
            x.writeEmptyElement("meta"); x.writeAttribute("charset", "utf-8");
            x.writeEmptyElement("meta"); x.writeAttribute("http-equiv", "Content-Security-Policy");
            x.writeAttribute("content", "default-src 'none'; base-uri 'none'; form-action 'none'");
            tag(x, "title", "Informe de conversión · Bedrock2Java"); x.writeEndElement();
            x.writeStartElement("body"); tag(x, "h1", "Informe de conversión · Bedrock2Java");
            for (Line v : summary(m)) line(x, v);
            tag(x, "h2", "Resultados por propiedad");
            if (m.path("findings").isEmpty()) tag(x, "p", "Sin hallazgos.");
            for (JsonNode f : m.path("findings")) {
                x.writeStartElement("section"); tag(x, "h3", f.path("code").asText());
                for (Line v : details(f, m.path("phase").asText(), m.path("offline").asBoolean())) line(x, v);
                x.writeEndElement();
            }
            for (String key : List.of("versions", "hashes")) {
                tag(x, "h2", key.equals("versions") ? "Versiones verificadas" : "Archivos y huellas SHA-256");
                if (m.path(key).isEmpty()) tag(x, "p", "Sin datos.");
                for (var e : m.path(key).properties()) line(x, new Line(e.getKey(), e.getValue().asText()));
            }
            x.writeEndElement(); x.writeEndElement(); x.writeEndDocument(); x.close();
        } catch (XMLStreamException failure) { throw new IOException("REPORT-001"); }
        return "<!doctype html>\n" + out + "\n";
    }

    private static void tag(XMLStreamWriter x, String tag, String content) throws XMLStreamException {
        x.writeStartElement(tag); x.writeCharacters(content); x.writeEndElement();
    }
    private static void line(XMLStreamWriter x, Line l) throws XMLStreamException {
        tag(x, "p", l.label() + ": " + l.value());
    }

    static String log(JsonNode m) {
        StringBuilder out = new StringBuilder("Bedrock2Java: informe de conversión\n");
        for (Line l : summary(m)) append(out, l);
        for (JsonNode f : m.path("findings")) for (Line l : details(f, m.path("phase").asText(), m.path("offline").asBoolean())) append(out, l);
        for (String key : List.of("versions", "hashes")) for (var v : m.path(key).properties()) {
            append(out, new Line(key.equals("versions") ? "Versión" : "SHA-256", v.getKey() + ": " + v.getValue().asText()));
        }
        return out.toString();
    }
    private static void append(StringBuilder b, Line l) {
        b.append(l.label()).append(": ").append(l.value().replace("<", "\\u003c").replace(">", "\\u003e")).append('\n');
    }
}
