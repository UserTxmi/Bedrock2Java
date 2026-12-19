# E02 · Cómo comprobar la inspección sin leer código

## Versión y requisitos

Plan de prueba, no una aplicación disponible en la base. Dirección entregará el candidato identificado, huellas, guía de inicio, herramientas verificadas y entradas permitidas en un entorno privado. Primera comprobación en Linux x64 con almacenamiento compatible. Windows sigue pendiente de prueba nativa; no omitir los controles. No hace falta Minecraft, Gradle ni conexión para inspeccionar con la aplicación instalada. No uses add-ons personales ni carpetas del juego.

## Addon y resultado esperado

[Graves 2.1.4](TOOLS.md), revisión `fcbe5c527a662dcc66c96e7eccad8977201a3470`. Dos paquetes llamados Graves, enlazados en ambos sentidos por UUID de cabecera y versión, no por el nombre. Al retirar uno, el otro debe mostrar una dependencia faltante.

| Paquete | Identidad | Qué deberías ver |
|---|---|---|
| Comportamiento (BP) | `f5741565-6be8-4ad5-879a-130c644ff694` | 6 archivos: manifiesto, una entidad `hatchi:grave`, tres funciones inertes y `functions/tick.json` en otros. |
| Recursos (RP) | `6181e449-d2b7-4482-8740-544e645bdd5f` | 13 archivos: manifiesto, entidad de cliente `hatchi:grave`, geometría `geometry.grave`, partícula `hatchi:open_grave`, ocho traducciones y una textura. |

En conjunto: **19 archivos, cuatro definiciones, dos dependencias coincidentes y ninguna faltante**. La entidad y su representación de cliente comparten nombre pero cuentan por separado. El informe no afirma que haya un mod equivalente.

## Pasos y comandos exactos

El candidato deberá ofrecer estos casos con un lanzador en español, sin editar archivos a mano. Equivalentes desde una carpeta privada nueva, con `bin/`, `entradas/` y `salidas/` preparadas:

```sh
bin/bedrock2java inspect --input entradas/Graves --output salidas/carpeta
bin/bedrock2java inspect --input entradas/Graves.zip --output salidas/zip
bin/bedrock2java inspect --input entradas/Graves.mcaddon --output salidas/addon
bin/bedrock2java inspect --input entradas/BP.mcpack --output salidas/bp
bin/bedrock2java inspect --input entradas/RP.mcpack --output salidas/rp
```

1. Abrí `report.html` en cada salida. Los tres primeros inventarios deben coincidir aunque cambie el lugar donde aparece cada archivo. Buscá las dos relaciones y las cuatro definiciones. No debe crearse ningún proyecto o mod.
2. En BP solo, falta el UUID del RP; en RP solo, falta el del BP. Deben verse el paquete que lo pide, la versión 2.1.4 y el origen `/dependencies/0` de su manifiesto. El código 2 en esos casos es esperado: hay informe y un problema de contenido. Volvé al conjunto completo en una salida nueva: el problema desaparece.
3. Comprobá en copias preparadas una versión distinta y un paquete duplicado. El informe debe distinguir ambos casos de una ausencia. Una entrada insegura se rechaza sin crear salida. Una salida ocupada se preserva entera. El verificador debe contrastar HTML, JSON, registro y originales sin exigir leer código.
4. Para repetir, elegí una carpeta de salida nueva. No borres las pruebas previas. Ante una discrepancia, informá caso y texto visible sin adjuntar datos personales.

## Prueba individual y servidor dedicado

No aplica a inspección. La regresión de `convert` de E01 se verifica aparte sobre el candidato integrado, solo con autorización. No repetir por defecto las pruebas personales ni extrapolar resultados a otros add-ons.

## Resultados observados y defectos

Pendientes de integración y de candidato. Los recuentos anteriores son expectativas de referencia, no resultados del inspector.

## Decisión del director y fecha

Solo Tomás acepta o rechaza el candidato identificado. Pendiente.
