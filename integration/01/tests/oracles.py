"""D139 test data, fixed before launch; not production validation, localization or a phrase protocol.

Eight examples use the B R3 reviewed vectors F01–F08 (es1-oracles.json at 4780d2a).
CACHE uses C R5's offline missing/invalid Failed plus A's operational impact and action.
No output file, provider implementation, translator or project path is read by this oracle.
"""
EXACT_ACTION = {
    "EXACT-ID": "Se conservó el identificador original.",
    "EXACT-NAME": "Se conservó el nombre visible tal como está escrito.",
    "EXACT-STACK": "Se conservó la cantidad máxima por pila.",
    "EXACT-ICON": "Se conservaron sin cambios los bytes del PNG al que apunta el atlas."
}
STRICT_LOSS = [
    "El objeto de origen pide brillo y e01/v1 no puede conservarlo.",
    "El objeto no se puede convertir sin perder el brillo.",
    "Se rechazó el objeto sin generar un plan.",
    "Si necesitás conservar el brillo, no uses la conversión parcial: e01/v1 no puede reproducirlo."
]
PERMISSIVE_LOSS = [
    "El objeto de origen pide brillo y e01/v1 no puede conservarlo.",
    "El objeto convertido no tendrá brillo.",
    "Se omitió el brillo en el plan, tal como permite el modo permisivo.",
    "Si necesitás conservar el brillo, no uses la conversión parcial: e01/v1 no puede reproducirlo."
]
OTHER = {
    "TEXTURE-001": ["Falta el archivo PNG al que apunta la entrada del atlas.","No se puede generar un plan completo que conserve el contenido del paquete.","Se rechazó la captura del paquete sin generar un plan.","Restaurá el PNG indicado por el atlas."],
    "ITEM-001": ["El nombre visible no cumple los requisitos de texto sin formato.","No se puede generar un plan completo que conserve el contenido del paquete.","Se rechazó la captura del paquete sin generar un plan.","Escribí un nombre en texto sin formato: hasta 80 valores escalares Unicode, no solo espacios y sin controles ni códigos de formato."],
    "CACHE-001": ["Falta la caché verificada o no es válida.","No se publicó.","Detener la conversión.","Comprobá la integridad de la caché privada y las versiones fijadas."],
}
def prose(code, fidelity):
    if code in EXACT_ACTION:
        return ("e01/v1 admite esta propiedad del objeto.", "El valor se mantiene sin cambios en el plan.",
                EXACT_ACTION[code], "No hace falta corregir nada.")
    if code == "LOSS-001":
        return {"UNSUPPORTED": STRICT_LOSS, "PARTIAL": PERMISSIVE_LOSS}[fidelity]
    return OTHER[code]

LOSS_LINE = "Pérdida: El brillo del objeto no se conserva."
# Independent sample of the public, safe guidance; no production behavior depends on it.
GUIDANCE = {
    "PATH-001": ("Revisá los nombres y las extensiones de archivo permitidas (.json y .png). "
                 "Comprobá si hay archivos o directorios inesperados o enlaces, y si la entrada y la salida están en directorios separados."),
    "CACHE-001": ("Con --offline, comprobá que la caché privada sea legible, íntegra y contenga las versiones fijadas. "
                  "Si falta una dependencia, preparala por un medio autorizado y verificá su huella antes de reintentar."),
    "ITEM-001": "Revisá el diagnóstico y la propiedad señalada antes de reintentar.",
    "LOSS-001": "Si necesitás conservar el brillo, no uses la conversión parcial.",
    "TEXTURE-001": "Restaurá el PNG referenciado y comprobá que el atlas apunte a ese archivo.",
    "OUTPUT-001": "Elegí otro destino nuevo; no borres ni reemplaces la salida anterior.",
}
