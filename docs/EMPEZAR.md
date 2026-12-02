# Instalación y primeros pasos

Esta beta publica el código fuente. Aún no se ofrece una APK de distribución firmada. Puedes compilar una versión de desarrollo siguiendo [Compilar](COMPILAR.md); para uso habitual conviene esperar a la APK pública.

## Si ya tienes MorpheFlow funcionando

Conserva tu repositorio privado y tu firma. MorpheFlow Manager es su interfaz Android; el repositorio público de esta app no sustituye tu automatización privada. Conecta el repositorio existente desde Ajustes → Conexiones. La app no debe pedirte sustituir una firma que ya usas.

## Si empiezas desde cero

1. Crea un repositorio privado vacío en GitHub. Primeros pasos enlaza el formulario y explica el acceso necesario.
2. Conecta ese repositorio con una credencial limitada a él. Preparar el motor necesita Contents y Workflows de escritura; configurar la firma, Secrets de escritura; consultar compilaciones, Actions de lectura.
3. Prepara el motor. Exporta tu propia clave PKCS12 desde Morphe, selecciónala dentro de Flow e introduce su contraseña en el campo protegido. No publiques la clave ni la contraseña.
4. En Morphe activa la copia automática de selecciones en una carpeta, preferiblemente sin incluir la clave de firma. Conecta esa misma carpeta en Flow con permiso de solo lectura.
5. Parchea una app en Morphe y espera a su copia, o usa Respaldar ahora. En Flow aparecerá para preparar su automatización: revisa el original, versión, firma y parches.
6. Elige si quieres Seguir mis cambios en Morphe. Tras la primera publicación correcta, conecta la app con Obtainium.

Después de preparar la firma puedes retirar los permisos de Workflows y Secrets que ya no necesites. Conserva Contents de escritura para guardar perfiles y Actions de lectura para consultar ejecuciones. Obtainium necesita su propio acceso a tu repositorio; Flow no le copia su credencial.

## Para recoger un cambio ahora

En Morphe usa Respaldar ahora; en Flow, Comprobar ahora desde el botón +. Esto recoge la selección, pero no garantiza una compilación e instalación inmediatas. Revisa las ejecuciones en GitHub y comprueba Obtainium.

Una app con otra firma no se puede actualizar conservando sus datos mediante una APK firmada con tu clave. Flow bloquea ese caso. No desinstales una app para resolverlo sin haber decidido qué hacer con sus datos.
