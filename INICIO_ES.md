# Bedrock2Java · Inicio de la FASE 00.10

**Archivo histórico, no ejecutar estos pasos de inicialización.** El repositorio ya existe. E01 quedó identificada como `stage-01`. Para E02 consultá el [plan de verificación](docs/stages/02/ACCEPTANCE_ES.md).

Se aprobaron D01–D100. Este paquete prepara el repositorio y los encargos. Todavía no hay un conversor ejecutable. El nombre previsto del repositorio es Bedrock2Java. No se comprobó su disponibilidad ni se publicó el contenido.

## Preparar la base una sola vez

1. Revisá el contenido y la licencia. Creá un repositorio público vacío con el nombre elegido, sin inicializar README, licencia ni gitignore. Usá una carpeta nueva. Conservá intacto Bedrock-Port-Toolkit.
2. Extraé el ZIP. Abrí una terminal dentro de la carpeta Bedrock2Java, junto a README.md. Verificá que no esté dentro de otro repositorio. Reemplazá OWNER por el propietario real en los comandos. Si el remoto ya tiene historial, detené la inicialización y revisalo antes de continuar.
3. Usá tu identidad de propietario para la carga inicial. Revisá lo preparado con git status antes del commit. No incluyas credenciales ni addons privados.

```sh
git init -b main
git add .
git status --short
git commit -m "docs: establish Bedrock2Java planning baseline"
git remote add origin https://github.com/OWNER/Bedrock2Java.git
git push -u origin main
git branch research/env-01
git push origin research/env-01
git rev-parse HEAD
```

4. Conservá el SHA completo que devuelve el último comando. Protegé main antes de dar permisos de escritura. Usá la lista de CONTRIBUTING.md. No marques controles de CI inexistentes como obligatorios. La configuración remota sigue pendiente.
5. Conectá cada cuenta al nuevo repositorio con permisos limitados. Verificá qué identidad usa cada una. No entregues contraseñas ni tokens por chat. Conservá la aprobación de main bajo tu control.
6. Reemplazá OWNER y SHA_BASE en cada mensaje. Los tres DOTs deben recibir exactamente el mismo SHA. Enviá un mensaje por cuenta. Las ramas de trabajo son hermanas de research/env-01 y cada una modifica un informe distinto.

## Encargos para copiar

### DOT 01 · A

> Ejecutá únicamente ENV-01-A en https://github.com/OWNER/Bedrock2Java desde el commit SHA_BASE. Leé mediante delegación AGENTS.md, docs/env/ENV-01.md y docs/env/A.md. Delegá todo el trabajo técnico a GPT Astra 6.2 Max, hasta tres subagentes simultáneos sin delegación recursiva. Autorizo subir únicamente el informe docs/env/A.md a research/env-01-a y abrir un PR en borrador hacia research/env-01. No hagas merge ni modifiques main. Si una prueba se bloquea, continuá con las independientes. Entregame en español resultados, evidencias, SHA remoto, enlace al PR, limitaciones y alternativas. No inicies TECH-01.

### DOT 02 · B

> Ejecutá únicamente ENV-01-B en https://github.com/OWNER/Bedrock2Java desde el commit SHA_BASE. Leé mediante delegación AGENTS.md, docs/env/ENV-01.md y docs/env/B.md. Delegá todo el trabajo técnico a GPT Astra 6.2 Max, hasta tres subagentes simultáneos sin delegación recursiva. Autorizo subir únicamente el informe docs/env/B.md a research/env-01-b y abrir un PR en borrador hacia research/env-01. No hagas merge ni modifiques main. Si una prueba se bloquea, continuá con las independientes. Entregame en español resultados, evidencias, SHA remoto, enlace al PR, limitaciones y alternativas. No inicies TECH-01.

### DOT 03 · C

> Ejecutá únicamente ENV-01-C en https://github.com/OWNER/Bedrock2Java desde el commit SHA_BASE. Leé mediante delegación AGENTS.md, docs/env/ENV-01.md y docs/env/C.md. Delegá todo el trabajo técnico a GPT Astra 6.2 Max, hasta tres subagentes simultáneos sin delegación recursiva. Autorizo subir únicamente el informe docs/env/C.md a research/env-01-c y abrir un PR en borrador hacia research/env-01. No hagas merge ni modifiques main. Si una prueba se bloquea, continuá con las independientes. Entregame en español resultados, evidencias, SHA remoto, enlace al PR, limitaciones y alternativas. No inicies TECH-01.

## Cómo evaluar los resultados

Compará los tres informes por capacidad. Verificá las ramas y que cada PR solo cambie el informe asignado. Si dos DOTs usan la misma identidad de GitHub, registralo antes de exigir revisiones por identidad. Comprobá la persistencia en una segunda sesión. Cada limitación debe tener una alternativa demostrada o quedar pendiente.

ENV-01 puede cerrarse con limitaciones documentadas. La siguiente decisión es dónde ejecutar TECH-01 según esas evidencias. La prueba técnica y E01 todavía no están autorizadas. UI-01 identifica provisionalmente el incremento gráfico posterior a E11, sin renumerar E12–E53.
