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

## Selecciones privadas predefinidas

El Manager consulta `.morpheflow/app-presets.json` en el repositorio privado conectado mediante Contents de GitHub. Las selecciones de esquema 1 aparecen en **Aplicaciones → Por preparar** y permanecen vinculadas a ese repositorio. El asistente comprueba la firma personal, pide seleccionar el APK original y solicita confirmación antes de guardar el perfil. Para Firefox, el preset puede indicar `originalSource: "mozilla-archive"` para futuras comprobaciones del motor. El asistente exige la firma pública verificada de Mozilla para el APK original de este proveedor.

El motor declara `localPatchBundles: true` e `isolatedLocalSigning: true` para fuentes privadas, y `mozillaArchiveOriginal: true` para obtener originales del archivo de Mozilla. Cada fuente local referencia un MPP y los metadatos de opciones del CLI bajo `.morpheflow/patch-sources/`, con versión y ambas huellas SHA-256. El MPP se verifica mediante la API autenticada del repositorio y no se incluye en el APK del Manager. Los cambios de selección de la fuente privada se revisan manualmente en el repositorio. Las nuevas preparaciones privadas quedan en pausa. La primera publicación del Firefox con fuente privada requiere verificar la combinación de Firefox y Windscribe.

El parcheo de fuentes privadas se ejecuta en un runner sin clave de firma, con acceso de lectura al repositorio. Otro runner comprueba el candidato y lo firma sin ejecutar el paquete de parches. Si falta la revisión física vinculada al candidato exacto, conserva un artefacto privado temporal para probarlo y no crea una release. Actualizar la app o la fuente exige comprobar de nuevo su compatibilidad; una selección fijada para una versión no garantiza que funcione con la siguiente.

## Avisos de las comprobaciones periódicas

Se utiliza la revisión existente cada seis horas. Un bloqueo de una app conserva la última release válida y permite revisar las demás. El resumen de Actions y una incidencia privada indican la app, la versión y arquitectura solicitadas, la build recibida, el paso y el enlace a la ejecución. La misma causa no genera avisos repetidos; un cambio de causa o su resolución sí actualiza la incidencia. Recibirlos por correo depende de la configuración de notificaciones de GitHub.

Una ejecución correcta de la revisión puede contener perfiles bloqueados: el resumen los marca **Bloqueada · no publicada**. Los fallos de infraestructura o del registro de incidencias mantienen la ejecución fallida.
