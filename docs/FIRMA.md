# Firma de distribución

Desde la versión 0.7.4 se usa una clave de distribución propia, distinta de la firma de desarrollo de la beta. El APK incorpora la prueba de rotación desde la firma anterior y permite actualizar sobre ella conservando los datos en Android compatible. La rotación se aplica desde Android 9 (API 28); Android 8 usa la firma anterior para compatibilidad.

Certificado de distribución SHA-256:

`11b5bb6b64691192b619314a9b6f684ae94cb443f7012fb4e334ee9bcc43a512`

Certificado anterior del gestor SHA-256:

`358674e7b0f3d2d6cc0e8634983563171d02f75c34045dd5cf55eaa7a3d8a7f2`

Los certificados son públicos. Las claves privadas y sus contraseñas no se publican ni se incluyen en el código, en la APK o en las pruebas. El proceso de distribución conserva la prueba de rotación y no habilita la capacidad de volver a firmar actualizaciones modernas con la clave anterior.

La clave de distribución está cifrada en el entorno privado de publicación. La compilación de CI genera una APK sin firma; no tiene acceso a esas claves. Una compilación local con tu propia clave no permite actualizar la APK oficial conservando sus datos.

Se comprobó la actualización desde 0.7.3 en Android virtual conservando UID, fecha de primera instalación, preferencias y una credencial ficticia cifrada con Android Keystore. La actualización física desde 0.7.3 mediante Obtainium y Shizuku también conservó datos, permiso de carpeta y el acceso cifrado de GitHub. [Validación](VALIDACION.md). El almacén cifrado local no sustituye una copia de recuperación independiente fuera del PC.

Esta firma identifica únicamente a MorpheFlow Manager. No sustituye la clave exportada de Morphe que usa cada persona para firmar sus apps parcheadas.

Obtainium comprueba todos los certificados que aparecen en la firma y su historial. La configuración de importación publicada permite los dos certificados verificados de esta transición; no desactiva la verificación. Si una configuración antigua permite solo uno, vuelve a importar la configuración actual del gestor y confirma la sustitución de esa entrada.

La identidad de distribución dispone de una copia independiente cifrada con contraseña, guardada fuera del PC y del repositorio público. Se comprobó descargándola y firmando una APK con las claves recuperadas, sin utilizar la bóveda de Windows original. La contraseña se conserva por separado; esa copia no contiene credenciales de GitHub ni las claves de las apps parcheadas.
