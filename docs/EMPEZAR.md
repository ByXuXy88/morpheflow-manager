# Instalación y primeros pasos

Descarga el archivo **MorpheFlow-Manager-*.apk** desde la [última versión estable](https://github.com/ByXuXy88/morpheflow-manager/releases/latest) e instálalo. Necesitas Android 8 o posterior. GitHub también ofrece archivos Source code para consultar el código fuente.

Para recibir próximas versiones con Obtainium, importa el archivo **Obtainium-MorpheFlow-Manager.json** adjunto en esa publicación. Incluye las betas, filtra la APK del gestor y configura Shizuku. Revisa y confirma la importación. La instalación silenciosa requiere tener Shizuku operativo y habilitarla en los ajustes de Obtainium. Puedes elegir una comprobación cada hora en Ajustes → Actualizaciones; Android puede retrasarla. Esta frecuencia no modifica el horario de compilación de la nube.

Si usabas la beta local compatible, actualiza **sin desinstalar**. El APK conserva la continuidad de firma para mantener sus datos. Una compilación de otra persona con su propia firma puede ser incompatible. [Firmas](FIRMA.md).

## Ver los pasos en vídeo

1. [Instalar MorpheFlow Manager](https://github.com/ByXuXy88/morpheflow-manager/releases/download/v0.7.6/01-instalar-morpheflow.mp4): desde la APK descargada hasta el primer inicio.
2. [Conectar Obtainium](https://github.com/ByXuXy88/morpheflow-manager/releases/download/v0.7.6/02-conectar-obtainium.mp4): importar la configuración pública y comprobar la versión instalada.

Son demostraciones reales de la beta 0.7.6 sin cuentas ni datos personales; los pasos se mantienen en 0.7.10. La instalación silenciosa requiere configurar Shizuku y sus permisos; el segundo vídeo muestra el seguimiento de actualizaciones.

## Si ya tienes MorpheFlow funcionando

Conserva tu repositorio privado y tu firma. MorpheFlow Manager es su interfaz Android; el repositorio público de esta app no sustituye tu automatización privada. Conecta el repositorio existente desde Ajustes → Conexiones. La app no debe pedirte sustituir una firma que ya usas.

## Si empiezas desde cero

1. Crea un repositorio privado vacío en GitHub. Primeros pasos enlaza el formulario y explica el acceso necesario.
2. Conecta ese repositorio con una credencial limitada a él. Preparar el motor necesita Contents y Workflows de escritura; configurar la firma, Secrets de escritura; consultar compilaciones, Actions de lectura.
3. Prepara el motor. Exporta tu propia clave PKCS12 desde Morphe, selecciónala dentro de Flow e introduce su contraseña en el campo protegido. No publiques la clave ni la contraseña.
4. En Morphe activa la copia automática de selecciones en una carpeta, preferiblemente sin incluir la clave de firma. Conecta esa misma carpeta en Flow con permiso de solo lectura.
5. Parchea una app en Morphe y espera a su copia, o usa Respaldar ahora. En Flow, abre **Preparar automatización** y selecciona un original **APK, XAPK o APKM**. El asistente localiza el APK base y lee la versión y la firma. Revisa los datos y la selección antes de guardar.
6. Elige si quieres Seguir mis cambios en Morphe. Tras la primera publicación correcta, conecta la app con Obtainium.

El archivo que eliges sirve para comprobar la identidad de la app en el móvil. MorpheFlow guarda esa referencia y busca por su cuenta una compilación original compatible en cada revisión. Si el original viene dividido, el motor comprueba sus partes antes de parchearlo. Obtainium recibe el APK firmado que publica el flujo.

Después de preparar la firma puedes retirar los permisos de Workflows y Secrets que ya no necesites. Conserva Contents de escritura para guardar perfiles y Actions de lectura para consultar ejecuciones. Obtainium necesita su propio acceso a tu repositorio; Flow no le copia su credencial.

## Para recoger un cambio ahora

En Morphe usa Respaldar ahora; en Flow, Comprobar ahora desde el botón +. Esto recoge la selección, pero no garantiza una compilación e instalación inmediatas. Revisa las ejecuciones en GitHub y comprueba Obtainium.

Una app con otra firma no se puede actualizar conservando sus datos mediante una APK firmada con tu clave. Flow bloquea ese caso. No desinstales una app para resolverlo sin haber decidido qué hacer con sus datos.
