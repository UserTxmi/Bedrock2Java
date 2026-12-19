# E01 · Aceptación funcional D145 · 19/12/2026

**Aprobada y cerrada.** Se aceptó el candidato privado D141 con la evidencia de D140 y D144, en Linux x64 y almacenamiento temporal privado compatible. Solo se verificó el perfil sintético de un objeto y un icono estático, con BP y RP descomprimidos. [Identidades y huellas](INTEGRATION.md). Los pasos originales se conservan como referencia: no reutilices las ejecuciones consumidas ni mezcles las dos variantes en una misma instancia.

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

Se obtuvieron los dos proyectos, mods e informes en español. La textura ausente produjo TEXTURE-001 y el destino ocupado produjo OUTPUT-001 sin reemplazar archivos. Se verificaron el nombre, la hoja verde, las pilas 12+1 y 3+1 y la persistencia en individual y en servidor dedicado local autenticado con un jugador, incluida la reconexión y el reinicio. Los mods de D144 coincidieron con los probados. Ante un incidente, conservá la salida y comunicá el diagnóstico sin compartir datos privados.

No se acreditaron Windows nativo, conversión directa sobre Btrfs, desconexión física, dos jugadores simultáneos ni pruebas automáticas dentro del juego. La reconstrucción del proyecto editable requiere el operador, las herramientas fijadas y la caché verificada. No se promete compatibilidad con otros add-ons.

## Decisión del director y fecha

El director aprobó expresamente D145 el 19/12/2026. No quedan pruebas personales pendientes de este candidato. La consolidación de etapa se autorizó por separado en D146; no incluye fusionar a main, publicar una versión ni iniciar E02.
