# E01 · Plan de aceptación (todavía no hay candidato)

## Versión y requisitos

El candidato deberá indicar SHA, huellas, sistema probado, instalación privada de Java 25, Minecraft Java 26.3, Fabric Loader 0.20.1 y Fabric API 0.169.0+26.3. No uses un perfil o mundo existente. La primera compilación puede necesitar descargas; no aceptes condiciones automáticamente.

## Addon y resultado esperado

Lima: hoja verde, nombre Test Lima y máximo 12. En una carpeta nueva deben quedar el proyecto editable, un solo mod instalable, report.html, report.json y conversion.log. El informe explica resultados y pérdidas sin leer código.

## Pasos y comandos exactos previstos para la distribución

```text
bedrock2java convert --input examples/lima --output resultados/lima --mode strict
bedrock2java convert --input examples/missing --output resultados/falta --mode strict
```

El primero debe terminar con éxito. El segundo debe indicar TEXTURE-001, sin crear un mod ni tocar Lima. Repetí el primero con la misma salida: debe rechazarla y conservar lo anterior. Usá otra carpeta para cada nueva conversión. El candidato incluirá variantes, rutas del lanzador por sistema y pasos para verificar integridad y recuperación.

## Prueba individual y servidor dedicado

En una instancia nueva, instalá únicamente el mod obtenido y la API indicada. En un mundo de prueba con comandos usá `/give @s b2j_demo:lima 13`: esperá 12+1, nombre y textura correctos. Guardá y reabrí. Repetí con los mismos archivos en un servidor local de prueba autenticado; con un único jugador, consola `give @a b2j_demo:lima 13`. Comprobá reconexión, apagado normal con `stop` y persistencia tras reiniciar. En otra instancia, con la variante de máximo 3, pedí 4 y verificá 3+1. No mezcles variantes. No se autoriza iniciar el juego desde dirección.

## Resultados observados y defectos

Sin pruebas de producto todavía. Anotar sistema, variante, paso, esperado, observado y código. Ante falla, preservar la salida y comunicar el diagnóstico sin compartir datos privados.

## Decisión del director y fecha

Pendiente de prueba y aceptación o rechazo explícito por Tomás.
