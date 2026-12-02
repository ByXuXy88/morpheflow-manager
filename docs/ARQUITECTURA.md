# Arquitectura

| Componente | Responsabilidad |
| --- | --- |
| Morphe | Parcheo manual, selección y copias según su configuración. |
| Manager | Asistente, perfiles, consentimiento, estado de conexiones y comparación del APK instalado. |
| Carpeta SAF | Acceso persistente de solo lectura a las selecciones de la copia más reciente. |
| GitHub Actions privado | Resolver fuentes y originales compatibles, verificar, parchear, firmar y publicar. |
| Obtainium | Comprobar publicaciones, descargar e instalar según su configuración. |
| Shizuku | Instalación autorizada cuando Obtainium lo usa. |

Manager no necesita modificar Morphe ni usar su cuenta. MorpheFollow sincroniza solo las apps con consentimiento explícito, conserva pausas y comprueba revisiones antes de escribir. Una fuente nueva, otra firma o cambios simultáneos requieren revisión.

La credencial de GitHub permanece cifrada con Android Keystore y vinculada al repositorio. Las peticiones autenticadas rechazan redirecciones. Las consultas públicas de la última publicación admiten una sola redirección al identificador numérico del mismo servicio de GitHub, sin credenciales.

La importación de firma cifra los secretos con crypto_box_seal y la clave pública de GitHub. La clave y la contraseña no se guardan en preferencias ni se incluyen en las copias de configuración. No se puede sustituir una firma existente desde el asistente.
