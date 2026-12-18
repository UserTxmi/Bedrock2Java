# TECH-01 · Prueba del director

Este documento describe una prueba futura. La entrega de planificación contiene datos de ensayo y resultados esperados. Todavía no incluye un conversor ni un mod compilado.

## Antes de jugar

Pedí el commit integrado, los SHA-256, la versión del JDK, el proyecto generado, el JAR de producción, su informe y la guía de instalación. Usá perfiles y mundos de prueba separados para Ruby y Azure porque comparten el identificador del mod. La combinación propuesta es Minecraft Java 26.3, JDK 25, Fabric Loader 0.20.1 y Fabric API 0.169.0+26.3. Confirmá las versiones efectivamente validadas y usá inglés de EE. UU. para comprobar los nombres.

## Verificación

1. Convertí la carpeta input de ruby con la versión integrada. Comprobá que se generan proyecto, informe y JAR. Instalá el mod en el perfil de prueba.
2. Iniciá un mundo individual con comandos habilitados y el inventario vacío. Ejecutá `/give @s b2j_test:ruby 17`. Esperá el nombre Test Ruby, un rombo rojo y dos pilas de 16 y 1. Guardá, cerrá y volvé a entrar.
3. En otro perfil repetí con azure y `/give @s b2j_test:azure 9`. Esperá Test Azure, rombo azul y pilas de 8 y 1. Si ambas salidas son iguales, registrá un fallo.
4. Repetí cada caso en servidor dedicado de prueba con cliente y servidor compatibles. Conectate, obtené los objetos con permisos, pasalos a un segundo jugador si está disponible, reiniciá y verificá cantidades. Separá el resultado de reconexión del intercambio entre dos clientes.
5. Convertí missing en una carpeta vacía. Debe aparecer TEXTURE-001 con el recurso faltante. No debe generarse un JAR nuevo. Revisá que el intento tampoco altere una conversión válida anterior.

## Registro

| Prueba | Equipo y versión | Esperado | Observado | Evidencia | Estado |
|---|---|---|---|---|---|
| Ruby individual | | 16 + 1 | | | Sin probar |
| Azure individual | | 8 + 1 | | | Sin probar |
| Servidor y reconexión | | Persistencia | | | Sin probar |
| Dos jugadores | | Sincronización | | | Sin probar |
| Textura faltante | | Error controlado | | | Sin probar |

Registrá fallos con el caso mínimo, sistema operativo y registro sin datos privados. La aprobación de TECH-01 y el inicio de E01 requieren una decisión posterior.
