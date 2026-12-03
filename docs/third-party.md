Bibliotecas añadidas en 0.5.0

La navegación desde 0.5.5 usa AndroidX DynamicAnimation 1.1.0, bajo Apache-2.0: https://developer.android.com/jetpack/androidx/releases/dynamicanimation . La licencia Apache-2.0 está incluida entre los avisos del APK. Se utiliza para los muelles de la barra y el cambio de páginas, sin nuevos permisos.

La cabecera usa Quicksand, peso 400, del repositorio oficial Google Fonts: https://github.com/google/fonts/tree/main/ofl/quicksand . Su licencia SIL Open Font License 1.1 está en Quicksand-OFL.txt; el archivo se incluye en res/font/quicksand.ttf. Los iconos son vectores propios; los recursos de marca de Morphe no se redistribuyen.

LazySodium Android 5.2.0 (MPL-2.0): https://github.com/terl/lazysodium-android . Incluye libsodium (ISC): https://github.com/jedisct1/libsodium . JNA 5.17.0 (Apache-2.0 / LGPL-2.1; se utiliza bajo Apache-2.0): https://github.com/java-native-access/jna . Los avisos y licencias están incluidos en app/src/main/assets/licenses.

El formato de secretos se contrasta con la documentación oficial: https://docs.github.com/en/rest/guides/encrypting-secrets-for-the-rest-api . Se usa crypto_box_seal de libsodium, sin un esquema de cifrado propio.

La plantilla conserva el descargador utilizado por MorpheFlow y la licencia MIT original de holjab (AutoMorph) en vendor/morpheflow/LICENSE. Se reconoce también el trabajo de wiwek13 en morpheflow-portal. Package-Engine.py genera una lista permitida de archivos, sin perfiles, certificados o destinos de usuarios. El informe docs/engine-starter.json contiene las huellas por archivo. La plantilla usa motor y parches oficiales descargados en cada ejecución; su código no se incluye como implementación propia.

app/src/androidTest/assets/synthetic-signing.p12 es una clave ficticia de pruebas con contraseña pública fixture-only. Nunca se utiliza para firmar distribuciones y no se incluye en el APK principal.

Desde 0.7.5, Bouncy Castle Java 1.87 (licencia MIT) permite leer almacenes PKCS12 modernos en Android antiguos. Se utiliza una instancia explícita para la importación, sin registrar proveedores globales. Código y licencia originales: https://github.com/bcgit/bc-java/tree/r1rv87 . El aviso completo se incluye en app/src/main/assets/licenses/BouncyCastle-LICENSE.txt.


Desde 0.7.9, las tarjetas consultan los avatares públicos de los autores y el catálogo `patches-list.json` de las fuentes aprobadas. Los datos se descargan sin credenciales de GitHub y no se ejecuta código de los paquetes de parches. Las imágenes y descripciones pertenecen a sus autores; su visualización no implica afiliación. La interfaz propia toma como referencia visual [Morphe Manager 2.10.2](https://github.com/MorpheApp/morphe-manager/tree/v2.10.2), sin incorporar su implementación GPL. El logo de la fuente oficial se obtiene de Morphe instalado o de su imagen pública, y conserva su identidad de origen.
