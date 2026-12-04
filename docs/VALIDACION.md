# Validación y alcance

La beta local 0.7.3 pasó 15 comprobaciones de fuentes públicas y 12 de estado inicial en Android 17 físico. El asistente conservado desde 0.7.2 pasó otras 16 comprobaciones de interfaz y una revisión con configuración existente.

También se verificó un reinicio real: tras el desbloqueo local y la recuperación de la conexión, Android ejecutó una nueva lectura de la carpeta de Morphe sin abrir Manager ni forzar la tarea. Auditorías posteriores confirmaron acceso al repositorio, permiso de carpeta de solo lectura, perfiles, estados, seguimiento y apariencia. Esto no demuestra recuperación en frío en todas las redes.

Versiones anteriores probaron un cambio de selección en Morphe, su detección en segundo plano conservando una pausa, la compilación en GitHub y la actualización de una app abierta de prueba mediante Obtainium. No certifica todas las fuentes ni el efecto semántico de cada parche.

La versión pública elimina diagnósticos y registros de campo particulares. Conserva pruebas con fixtures y corrige una referencia documental a la licencia dentro de la plantilla del motor; la licencia del proyecto es MIT. La compilación de esta copia pública se comprueba por separado en CI. Los resultados de la beta instalada no se presentan como una prueba de cada compilación posterior.

Los informes personales, nombres de repositorios privados, inventarios del dispositivo, claves y credenciales no se publican. Lint conserva avisos existentes de internacionalización, preferencias y accesibilidad; no se presenta como libre de avisos. La 0.7.4 publica una APK de distribución firmada y no depurable. Se verificó la actualización desde 0.7.3 en Android virtual conservando identidad de instalación, preferencias y credencial ficticia cifrada. En Android 17 físico, Obtainium descargó la APK pública y la actualizó mediante Shizuku desde 0.7.3, sin desinstalar. Se conservaron identidad de instalación, ajustes, acceso cifrado de GitHub, permiso de carpeta, revisiones y estados de perfiles y consentimiento de seguimiento. El APK instalado coincide con la descarga pública y no es depurable. Se comprobó su apertura y se retiró el paquete temporal de auditoría. [Resultado público sin datos personales](validation-0.7.4.json).

La 0.7.5 se probó como APK de distribución firmada en un teléfono virtual con Android 8 (API 26, 1080 × 1920) y una tableta virtual con Android 16 (API 36, 2560 × 1600): 281 comprobaciones por dispositivo. Incluyen importación PKCS12 moderna, rechazo de contraseña incorrecta, conservación de clave y certificado tras cifrar los secretos, cifrado local, preparación, apariencia, navegación, conexión con Morphe, consentimiento por app, publicaciones, estado inicial y fuentes públicas. La matriz detectó el fallo de importación en Android 8 y la versión lo corrige sin registrar proveedores criptográficos globales. También se adaptaron dos comprobaciones que suponían un Android más reciente. [Resultado público](validation-0.7.5.json).

La copia independiente cifrada de la identidad de distribución se descargó y restauró; permitió firmar una APK sin usar la bóveda de Windows original. Es una prueba de recuperación de la firma del gestor, no de las claves personales de las apps parcheadas. El ciclo totalmente desatendido de una novedad real hasta su instalación permanece pendiente de una ejecución programada y de la instalación normal de Obtainium.

La 0.7.6 añade Android 9 (API 28) a la matriz y corrige la lectura de certificados de APK archivados en versiones del sistema que necesitan solicitar también GET_SIGNATURES. Se sigue exigiendo SigningInfo en API 28 o posterior, sin aceptar como sustituto un certificado antiguo del historial. Cada uno de los tres dispositivos virtuales —Android 8, Android 9 y tableta Android 16— pasó 283 comprobaciones. La transición real de la APK de desarrollo 0.7.3 a la de distribución 0.7.6 en Android 9 conservó UID, primera instalación, preferencias y credencial ficticia cifrada, verificando el certificado actual y el historial de rotación. [Resultados](validation-0.7.6.json).

La infraestructura de pruebas espera ahora a la reanudación efectiva tras recrear la pantalla con un límite de tiempo, aplica el tema antes de inspeccionar la actividad y aísla la animación de la barra del fondo continuo. Esto corrige esperas y referencias de pantalla caducadas en Android 9; no se han desactivado las animaciones de la app distribuida. El comportamiento del analizador está documentado en el [código AOSP de Android 9](https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-9.0.0_r47/core/java/android/content/pm/PackageManager.java) y en el [incidente del analizador de archivos de Android](https://issuetracker.google.com/issues/243324820).


## Inventario automático de fuentes · 0.7.7

La APK de distribución firmada pasó 93 comprobaciones en Android 16 y 82 en Android 8: inventario de fuentes, fuentes públicas, flujo de apps y estado inicial; Android 16 incluye la navegación animada. El inventario añade 16 casos sobre agrupación, parches elegidos por fuente, exclusión de apps pausadas, conservación de perfiles, publicación sin informe, fallos de red, huellas ausentes o cambiantes, cancelación y separación entre repositorios.

La interfaz de fuentes y el recorrido fuente → app → selección se revisaron en un emulador con datos ficticios. El inventario compara publicaciones; no certifica por sí solo los parches instalados. La comprobación de cada APK permanece en su ficha. Los horarios de GitHub y Android no son plazos garantizados.


## Recuperación de comprobaciones · 0.7.8

La APK de distribución firmada pasó 136 comprobaciones en Android 16 y 125 en Android 8. Incluyen 23 casos del respaldo: actividad reciente, trabajos en curso, pausas, solicitudes repetidas, fechas futuras, archivos ajenos, preparación atómica y conflictos de revisión. Se comprueba también que la activación y la desactivación quedan escritas en disco antes de programar o cancelar la tarea inicial. Otras cuatro comprobaciones de interfaz verifican que el consentimiento no se activa al cancelar.

El respaldo emplea una solicitud limitada en el repositorio y no modifica perfiles ni claves. Conserva el temporizador de GitHub y añade el trabajo de Android como respaldo. Ninguno proporciona un plazo máximo garantizado.


## Fuentes y parches · 0.7.9

La APK firmada pasó 122 comprobaciones en Android 16 y 111 en Android 8: once casos de metadatos de presentación, dieciocho recorridos de interfaz con escala normal y al 120 %, dieciséis del inventario y los controles de fuentes públicas, flujo de apps y estado inicial. Android 16 incluye la navegación animada.

Se comprueban parches de igual nombre destinados a apps distintas, rechazo de catálogos de otra versión, compatibilidad experimental, exclusión de opciones privadas y conservación de selecciones al desplegar, buscar y filtrar. Se revisó además la interfaz con fuentes reales en Android 17 físico y con datos ficticios en el emulador. La actualización física conservó identidad, firma, ajustes, acceso cifrado de GitHub, los catorce perfiles existentes y los permisos de conexión y seguimiento.

Los iconos se obtienen de las fuentes públicas o de la aplicación Morphe instalada. La presentación está implementada con Android Views propio; no se incorpora código de Morphe Manager. No se añaden controles de parcheo local, confianza de firma o prelanzamientos que Flow no soporte. Las descripciones conservan el idioma original del catálogo. La ausencia de catálogo se muestra explícitamente.

La recuperación automática de 0.7.8 produjo una ejecución real por `push`, iniciada por una solicitud de Android sin intervención del PC, con quince trabajos correctos. Esto verifica la comprobación y compilación automáticas; la instalación posterior es una fase separada y su temporizador no tiene un plazo máximo garantizado.

La 0.7.10 conserva estos controles y corrige el recorte del subtítulo en la vista de parches con la tipografía del dispositivo físico. El contador de cada app queda junto a su nombre y los títulos largos reservan espacio para ambos.

## Recorridos completos · 0.7.10

La misma APK de distribución firmada pasó la matriz completa en Android 8, Android 9 y tableta Android 16: **355 comprobaciones por dispositivo, 1065 en total**. El motor pasó también 29 pruebas de Node y 25 de Python. Dos referencias de las pruebas se adaptaron a la interfaz actual: el inventario de fuentes y los botones de la barra de navegación. No se modificó el comportamiento distribuido para hacerlas pasar.

En Android 17 físico se probaron dos apps nuevas desde el catálogo de Morphe: descarga del original recomendado, parcheo nativo, instalación mediante Shizuku, apertura, detección desde el respaldo, preparación guiada en Flow, compilación en GitHub, importación a Obtainium y actualización con la misma firma. Se verificaron los bytes instalados contra las publicaciones y se conservaron la primera instalación y las elecciones iniciales de las apps. Seleccionar un APK ya parcheado como original fue rechazado antes de guardar el perfil.

Los catorce perfiles existentes conservaron sus revisiones. Los catorce APK ya instalados coincidieron con sus últimas publicaciones, seleccionadas por fecha de publicación; cubren ocho repositorios de parches. Una segunda ejecución individual sin cambios conservó la misma publicación y el mismo archivo. Las ejecuciones de aceptación se solicitaron manualmente por app: no demuestran el temporizador automático ni certifican el efecto de todos los parches. [Resumen sin datos personales](validation-0.7.10.json).

En una de las apps nuevas se retiró después un parche con una dependencia opcional desde la interfaz de Morphe. Flow trasladó automáticamente la selección de cinco a cuatro parches al perfil existente y la nueva compilación terminó correctamente. Obtainium detectó y actualizó esa compilación aunque la versión de la app no había cambiado. Se verificaron los bytes instalados, la continuidad de firma y primera instalación, la apertura sin el aviso de la dependencia y el estado real de parches de Flow. La actualización física final se realizó después de recuperar la conexión remota sobre datos móviles; no necesitó USB ni reiniciar el teléfono.

## Alta limpia con repositorio real

La APK oficial 0.7.10, sin cambios, se instaló con datos vacíos en un Android 16 virtual. Mediante los formularios y confirmaciones reales del asistente se conectó un repositorio privado vacío, se preparó el motor y se importó una identidad PKCS12 nueva y desechable. Se comprobó el marcador de firma y la presencia de sus dos secretos cifrados de Actions, sin consultar sus valores.

Una selección sintética conocida se leyó desde una carpeta concedida con el selector de Android. Se comprobó el original de la primera app y se guardó su perfil mediante la interfaz. La primera compilación real terminó correctamente: la descarga coincidió con el manifiesto y su firma con la nueva identidad de pruebas. El repositorio y las claves de uso habitual se conservaron. La ayuda privada de entrada solo rellenó los campos protegidos; no sustituyó los servicios, las preferencias ni las respuestas de GitHub.

Esta prueba cubre el alta del motor, firma y primer perfil con GitHub real. Utilizó autenticación existente, un PKCS12 generado para laboratorio y una selección sintética: no certifica la creación de otra cuenta o token en la web de GitHub ni un nuevo parcheo dentro de Morphe en ese emulador. Esas entradas se distinguen de los recorridos físicos anteriores. La primera compilación se solicitó manualmente y queda fuera de la observación desatendida.

Se inició una ventana adicional de 72 horas para observar ejecuciones automáticas, publicaciones e instalaciones sin forzarlas ni reparar sus recibos. Su resultado permanece **pendiente** mientras no transcurra la ventana y se revisen las muestras. Un móvil sin cobertura representa falta de observación; un periodo sin nuevas versiones no demuestra una nueva instalación.
