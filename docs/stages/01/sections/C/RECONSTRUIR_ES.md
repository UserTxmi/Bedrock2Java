# Reconstruir el editable desde una copia externa · E01-C

**No alcanza con correr `./gradlew --offline build` dentro de `project/`.** Faltarían el repositorio de originales en la ruta esperada, la configuración local del plugin y la URL de metadatos. El operador de esta sección vuelve a verificar los originales y aplica la misma receta de compilación que el Backend (`e01-originals/v2`) a una copia de trabajo nueva. No requiere archivos de la compilación anterior ni instala nada en el perfil de Minecraft.

## Qué necesitás

- Un checkout confiable de Bedrock2Java en **la revisión del PR que produjo el editable** (`KIT`), no un checkout ni scripts provistos por el pack. La copia privada de los 14 archivos de `project/` puede estar en otra carpeta o volumen. Conservá aparte el proyecto y el JAR originales y anotá el SHA-256 de su recibo `Built`. Una carpeta generada sin ese recibo sirve para preparar, no para demostrar igualdad de dos JAR.
- Un host Linux x86-64 expresamente autorizado para esta ejecución, usuario sin privilegios, bubblewrap con namespaces reales y los nueve enlaces de bibliotecas revisados. La autorización local de D132 no se transfiere. La comprobación de datos se puede hacer sin esa capacidad; si no está disponible, **pará antes de la sonda dinámica y del build**. No pidas permisos ampliados ni uses solo el flag `--offline` como reemplazo.
- El JDK Temurin 25.0.5.1+2 verificado según [TOOLS](../../TOOLS.md); Gradle 9.8.2, Loom 1.19.6, Minecraft 26.3, Loader 0.20.1 y Fabric API 0.169.0+26.3. Dos cachés distintas de uso exclusivo: desarrollo y originales; nunca un Gradle home personal. No compartas la caché, el JDK ni los JAR de juego.

## 1. Preparar el entorno confiable

Desde Bash, poné rutas absolutas reales en las tres primeras variables. Trabajá en un árbol privado tuyo, sin terceros escribiendo a la vez. Las raíces deben ser distintas, no anidadas, sin links y con modo 0700. El launcher de desarrollo también necesita la distribución oficial Gradle 9.8.2: en el paso conectado, preparala siguiendo TOOLS antes de desconectarte.

```bash
set -eu
umask 077
export KIT=/ruta/al/checkout-confiable
export JAVA_HOME=/ruta/a/temurin-25.0.5.1
export E01_EDITABLE=/ruta/a/mi-copia-privada-de-project
export PATH="$JAVA_HOME/bin:$PATH"
export GRADLE_USER_HOME="$(mktemp -d)"         # desarrollo; se conserva para los pasos siguientes
export E01_VERIFIED_CACHE="$(mktemp -d)"      # solo originales con hash, separada del home anterior
(cd "$KIT" && python3 gradle/bootstrap.py)
"$KIT/gradlew" -p "$KIT" --no-daemon -Psection=C :build-adapter:cJdkEvidence
"$KIT/gradlew" -p "$KIT" --no-daemon -Psection=C :build-adapter:cPrepareOriginals
```

El último paso hace la preparación inicial **conectada**, desde orígenes fijos comprobados, sin lanzar Loom. Si ya tenés una caché privada de originales, usá su ruta en vez de crear otra y sustituí ese comando por `--offline -Psection=C :build-adapter:cPrepareOriginalsOffline`. En un host desconectado tenés que haber aprovisionado además el wrapper y las bibliotecas de **desarrollo** de esa revisión; `--offline` por sí solo no descarga ni valida ese bootstrap.

## 2. Desde la copia, primero solo datos

```bash
cd "$E01_EDITABLE"
export E01_EDITABLE="$(pwd -P)"
export E01_REBUILD_OUT="$(mktemp -d)"          # fuera de E01_EDITABLE, caché y KIT
"$KIT/gradlew" -p "$KIT" --no-daemon --offline -Psection=C :build-adapter:cEditablePrepareOnly
```

Esperá `PREPARED DATA ONLY`, 14 archivos del editable, catálogo `94b20051f58813d27b046cc2dc566c53283a841c9c11777ee99fbbefdd1f6145` y proyección `a8ce1c904e88ad48c083a9ddd731d2b41224886740424616e4666e812ce5a951`. Esto **no compila**. El operador autentica las seis piezas fijas de Gradle y las cuatro propiedades; rechaza scripts modificados, rutas inesperadas o salida previa. No importa homes mutables. El apéndice del build y el home de originales se vuelven a producir en un directorio privado nuevo, que la herramienta limpia al salir.

## 3. Compilar y comparar (solo en host habilitado)

En un host que cumpla el punto 1 y cuya ejecución esté autorizada, podés ejecutar primero la [sonda inocua y el control independiente](R2.md). No repitas la denegación histórica en un host sin cambios. El operador **exige su propia sonda** y no adopta la autorización de otro equipo.

```bash
"$KIT/gradlew" -p "$KIT" --no-daemon --offline -Psection=C :build-adapter:cEditableRebuildOffline
# Debe existir un único JAR, con el nombre del mod; el log incluye tamaño y SHA-256.
sha256sum "$E01_REBUILD_OUT"/*.jar
# Definí JAR_ORIGINAL con la ruta del JAR correspondiente al Built de este mismo proyecto.
cmp -- "$JAR_ORIGINAL" "$E01_REBUILD_OUT/$(basename "$JAR_ORIGINAL")"
```

Las librerías y el JDK se montan de solo lectura, el home y el directorio de compilación son nuevos y el proceso se ejecuta sin red y con plazo de 900 s. `cmp` debe terminar con código 0; distinguí diferencia binaria, fallo de compilación y falta de host. No uses el SHA-256 del **control D132** como valor esperado de tu mod. No modifiques el original para ocultar diferencias.

## 4. Prueba fija: Lima 12 → 3

En un host autorizado, el siguiente ensayo **solo** usa el plan Lima de referencia para pedirle al Backend su **primera** publicación. Exige un recibo `Built` e inspecciona ese JAR. Crea dos copias externas de los 14 archivos en el laboratorio indicado, no en el directorio temporal del Backend. Reconstruye la primera sin editar y exige igualdad binaria. Cambia únicamente `.stacksTo(12)` a `.stacksTo(3)` en el Java de la segunda copia; no vuelve a emitir desde Plan. Inspecciona ambos JAR sin cargar las clases: identificación `b2j_demo:lima`, constante de pila 12/3, PNG, metadatos y entrypoint. Para pasar, el segundo JAR debe diferir y se deben conservar proyecto, JAR y recibo originales. Los dos builds tienen homes nuevos.

```bash
export E01_REBUILD_LAB="$(mktemp -d)"          # salida vacía, privada, separada de cualquier caché
"$KIT/gradlew" -p "$KIT" --no-daemon --offline -Psection=C :build-adapter:cEditableLimaEvidence
```

Para ensayar **solo datos** en lugar de lanzar compilaciones, usá una carpeta de laboratorio vacía **distinta** y `:build-adapter:cEditableLimaDataOnly`. Este modo genera un editable inicial, hace las dos copias y verifica la preparación y el delta de fuente; no crea un JAR ni un recibo, no hace una sonda dinámica y no compara binarios. No hay equivalencia entre estos dos resultados.

El operador es una utilidad aparte del checkout confiable, no parte de la API de conversión ni un modo para ejecutar proyectos de terceros. Para una edición privada de fuentes/recursos revisados, trabajá en **otra** copia, seleccioná otra salida vacía y repetí el paso 3. Rechazá proyectos con scripts distintos en vez de desactivar las verificaciones. El operador no certifica jugabilidad, no ejecuta el juego y no escribe en `project/`.
