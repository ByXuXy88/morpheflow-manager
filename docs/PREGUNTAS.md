# Preguntas frecuentes

## ¿Hay que trasladar el repositorio de automatización?

No. El código de Manager puede ser público; tus perfiles, la firma y las publicaciones de automatización siguen en tu repositorio privado. Conserva el que ya funciona.

## ¿Por qué Morphe muestra parches antiguos si la app está actualizada?

Hay tres cosas distintas: el historial del último parcheo realizado en Morphe, los archivos de parches disponibles en sus fuentes y el APK que realmente está instalado. Una actualización llegada por Obtainium puede cambiar el APK sin actualizar ese historial.

Estado real de los parches compara hash y certificado del APK con el manifiesto de publicación y consulta por separado la versión estable de cada fuente. No reescribe el historial de Morphe ni actualiza por sí solo sus archivos de parches. Si vas a parchear manualmente en Morphe, actualiza sus fuentes antes.

Activar **Seguir mis cambios en Morphe** tampoco reescribe ese historial. Comprueba el estado real antes de ocultar una etiqueta: un historial antiguo y una actualización pendiente son situaciones distintas.

## ¿Los parches de Flow son diferentes?

Con la misma fuente, versión, selección y opciones se usan los mismos parches. La diferencia es el proceso y el momento de comprobación. Fuentes distintas, versiones preliminares u opciones distintas pueden dar resultados diferentes.

## ¿Cada cuánto se actualiza?

El motor incluido está configurado cada seis horas. Morphe tiene su frecuencia de copia, Android programa la lectura de Flow cada 15 minutos y Obtainium comprueba por su cuenta. Ninguno de estos intervalos es un máximo garantizado. GitHub puede retrasar o descartar tareas programadas y Android puede aplazar trabajos.

## ¿Se añaden todos los parches nuevos automáticamente?

No. El motor actualiza las fuentes y conserva tu selección. Un parche desaparecido, una opción inválida, otra firma o una incompatibilidad detienen la actualización. Las apps nuevas requieren la comprobación inicial y tu decisión de automatizarlas.

## ¿Por qué GitHub permite consultar pero no guardar?

Consultar no demuestra permiso de escritura. Comprueba caducidad, acceso al repositorio correcto y Contents de lectura y escritura. Para preparar workflows también se necesita Workflows de escritura. La ayuda de la app distingue estos casos. No pegues tokens ni capturas de credenciales en incidencias.

## ¿Hace falta pagar ChatGPT o mantener el PC encendido?

No. La app y GitHub Actions realizan el flujo configurado. GitHub aplica la cuota y facturación de tu cuenta; revisa sus límites, especialmente en repositorios privados. Obtainium y Shizuku realizan la parte de instalación en Android.

## ¿Obtainium indica que no coincide la firma al pasar de la beta local a 0.7.4?

La APK contiene la continuidad firmada desde la clave de desarrollo a la nueva clave de distribución. Obtainium comprueba tanto el certificado actual como el anterior del historial. Importa **Obtainium-MorpheFlow-Manager.json** desde la publicación actual y confirma la actualización de la entrada de Manager: incluye los dos hashes verificados. No hace falta desactivar la comprobación global ni desinstalar la app. Para otra APK o firma desconocida, conserva el bloqueo y revisa su origen.

## ¿No se puede abrir una clave .p12 en Android 8?

Actualiza Manager a 0.7.5 o posterior: corrige la lectura de almacenes PKCS12 modernos que algunos Android antiguos no reconocen. Selecciona la clave exportada de Morphe e introduce su contraseña original en el campo protegido. Una contraseña incorrecta, un archivo dañado o varias claves en el mismo archivo siguen deteniendo la importación; no los publiques para pedir ayuda.

## ¿Android no identifica la firma del APK original?

En Android 9 y algunas versiones posteriores, el analizador del sistema necesita una petición adicional para devolver sus certificados. Manager 0.7.6 incluye esa compatibilidad y conserva el certificado actual y el historial de rotación. Actualiza el gestor y vuelve a elegir el APK. Si la identidad sigue siendo ambigua, no se permite automatizarlo: revisa que sea el original correcto y no un contenedor XAPK o APKM.

## ¿El selector de archivos muestra «No se puede cargar contenido»?

Abre el menú lateral del selector de Android y entra en **Descargas**. Busca el APK dentro de esa ubicación o selecciónalo directamente. En la prueba física, la búsqueda general del sistema falló, pero la búsqueda dentro de Descargas permitió abrir el mismo archivo. No necesitas moverlo ni conceder acceso a todos los archivos.

Elige el **original sin parchear**. Si seleccionas el APK instalado o uno que ya tiene tu firma de Morphe, Flow lo rechaza y mantiene desactivada la automatización hasta comprobar un original válido.

## ¿La app parcheada pide microG RE?

Algunos parches, como **GmsCore support**, necesitan componentes adicionales para funciones concretas. Flow conserva la selección de Morphe; no instala esos componentes automáticamente. La firma correcta y una compilación terminada no demuestran que todas las funciones de la app funcionen.

Si no necesitas ese parche, abre **Morphe → Ajustes → Modo Experto**, vuelve a preparar la app con su original y desmarca **GmsCore support** antes de parchear. Puedes volver después al modo simple. Si prefieres conservarlo, sigue las instrucciones de su autor para sus dependencias.

Con **Seguir mis cambios en Morphe** activado, guarda una nueva copia desde Morphe y permite que Flow la lea. La selección actualizada se usará en la próxima compilación; después Obtainium debe descargar e instalar esa publicación. Hasta entonces, el APK instalado conserva la selección anterior. Se comprobó el traslado automático de una selección de cinco a cuatro parches, su compilación y su actualización mediante Obtainium sin reinstalar desde cero. El aviso desapareció al abrir la nueva compilación.


## ¿Puedo ocultar en Morphe las apps que ya gestiona Flow?

Sí. En Morphe, mantén pulsada una app, selecciona las que ya hayas decidido gestionar con Flow y elige **Ocultar**. En Morphe 2.10.2 puedes recuperarlas desde **Aplicaciones → Oculto**, pulsando la app que quieras mostrar.

Ocultar solo ordena la lista de Morphe: no desinstala las apps, no actualiza sus parches, no cambia sus selecciones guardadas ni pausa sus perfiles de Flow. Comprueba primero su estado real. En Flow puedes filtrar por **Automáticas**, **Por preparar** o **Pausadas**. Los juegos o las apps temporales pueden quedarse fuera de la automatización.

Una app nueva necesita comprobar su original, firma y selección antes de automatizarla. El seguimiento de cambios se decide por app: no sustituye tus perfiles existentes sin autorización.


## ¿La sección Fuentes se rellena sola?

Sí. «Parches de tus apps» lee los perfiles activos de tu repositorio y agrupa sus fuentes y parches elegidos. Las apps pausadas o por preparar quedan fuera. Toca una fuente para desplegar sus detalles y pulsa «Parches» o «Aplicaciones». La lista agrupa solo los parches elegidos por app. La comprobación de lo instalado sigue en la ficha de cada app.

Compara la última fuente estable con las fuentes declaradas en cada publicación verificable. Un informe antiguo o incompleto aparece sin verificación; no se deducen los parches del APK a partir de su número de versión. Una versión nueva de fuente puede producir exactamente el mismo APK para tu selección.

Se comprueba al cambiar los perfiles, al abrir la sección si ha pasado una hora y, con la carpeta de Morphe conectada, en el trabajo de fondo de Android con ese mismo intervalo orientativo. Puedes usar «Comprobar fuentes». Android y la conexión pueden retrasarlo. La fecha junto a la versión es la publicación estable de la fuente. Esto no acelera el horario de GitHub ni descarga fuentes dentro de Morphe.

Las fuentes guardadas a mano se mantienen aparte como enlaces para Morphe. Guardar una fuente no activa ninguna app ni añade todos sus parches.


## ¿Cómo funciona el respaldo de las comprobaciones?

Es opcional y se activa para el repositorio conectado en **Ajustes → Conexiones → Comprobaciones automáticas**. Al activarlo se programa una consulta inicial de fondo; después se aprovecha la tarea de la carpeta de Morphe. Android puede aplazarla.

| Situación | Qué hace Flow |
| --- | --- |
| GitHub ha iniciado una comprobación automática durante las últimas siete horas | Espera; no pide otra. |
| Hay una compilación en curso | Espera a que termine. |
| Falta una comprobación automática y no hay una solicitud reciente | Guarda una pequeña solicitud para que GitHub compruebe las apps activas. |
| El workflow está desactivado en GitHub | Respeta la pausa. |
| La solicitud existente tiene otro formato o las fechas no son fiables | No la sobrescribe; muestra que necesita revisión. |

Necesitas la carpeta de Morphe conectada, acceso a Internet, Contents de escritura y Actions de lectura. Para preparar el soporte en un motor anterior se necesita también Workflows de escritura una vez; el asistente explica el paso y solo cambia el workflow compatible y su indicador del motor. Un workflow personalizado se conserva para revisión. No se cambian apps, opciones ni claves de firma. La plantilla nueva ya incluye el soporte.

La solicitud no contiene credenciales ni datos del dispositivo. Puede consumir minutos de GitHub al iniciar una compilación. «Solicitud enviada» significa que se ha guardado, no que la actualización esté compilada o instalada: revisa GitHub y Obtainium para esas fases.

Cambiar de repositorio no traslada el consentimiento. Desactivarlo detiene nuevas solicitudes; una compilación ya iniciada puede continuar. El horario nativo de GitHub se mantiene. No requiere otra cuenta, un servicio externo ni el PC encendido.


## ¿Los iconos y las descripciones son los mismos que en Morphe?

Se muestra el avatar público de cada fuente, su nombre, la última versión estable y su fecha. Las tarjetas se despliegan dentro de la lista. «Parches» abre una vista por aplicación con búsqueda, filtros y definiciones de opciones, siguiendo la presentación de Morphe.

Las descripciones y versiones compatibles se leen del catálogo público `patches-list.json`, solo si declara la misma versión de la fuente. Algunas etiquetas de release contienen el catálogo anterior: en ese caso se consulta también la rama principal y se vuelve a exigir que la versión coincida. No se ejecuta código de parches en el móvil para mostrar esta información.

Si el autor no publica un catálogo compatible o la descarga falla, se conserva el nombre seleccionado y se indica que falta la descripción. El texto se muestra en el idioma original del autor; no se atribuye a Morphe una traducción que no se ha obtenido. Las opciones muestran sus definiciones públicas, sin revelar ni modificar tus valores guardados.
