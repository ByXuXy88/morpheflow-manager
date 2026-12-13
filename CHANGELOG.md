# Cambios

## 0.7.12

- Al preparar una automatización, el selector admite originales APK, XAPK y APKM. MorpheFlow identifica el APK base dentro del archivo y lee la versión y el certificado para el perfil.
- El asistente detecta partes ilegibles o ambiguas. La compilación comprueba las partes del original que descarga antes de parchearlo y sigue entregando un APK firmado a Obtainium.

## 0.7.11 · 10 de diciembre de 2026

- Selecciones privadas vinculadas al repositorio, con versión y huellas del paquete de parches y sus metadatos. El asistente verifica el original y guarda estas preparaciones en pausa.
- Originales de Firefox desde el archivo oficial de Mozilla, con firma de origen fijada y comprobación de compatibilidad. La primera publicación privada requiere un recibo de revisión del candidato exacto.
- Parcheo de fuentes privadas y firma en runners separados. Los candidatos pendientes de revisión se conservan temporalmente como artefactos privados.
- Avisos de bloqueo por perfil sin repetir la misma causa, dentro del horario existente de seis horas. Los demás perfiles pueden continuar.
- Conserva la distinción entre el paquete original y el instalado, incluidos YouTube y Music con cambio de identificador.
- Verificada la actualización de Manager en Android 17 y el alta de una preparación privada desde el asistente. Las pruebas físicas de Firefox con su VPN y del borrado selectivo al salir siguen pendientes; esta versión no las presenta como completadas.

## 0.7.10 · Versión estable · 4 de diciembre de 2026

- Promoción de la misma APK firmada que se distribuyó como beta: no requiere reinstalar ni cambiar la firma.
- Fuentes con avatar, versión y fecha; detalle de parches por app, descripciones, compatibilidad y opciones públicas. Corrección del espacio reservado a títulos largos y contadores.
- Matriz completa: 1065 comprobaciones en Android 8, 9 y 16; motor con 29 pruebas de Node y 25 de Python.
- Dos recorridos completos con apps nuevas en Android 17: Morphe, detección en Flow, preparación, compilación, Obtainium, firma y APK instalado.
- Cambio de selección en Morphe seguido automáticamente hasta una actualización instalada, conservando los datos aunque no cambie la versión de la app.
- Revisión de catorce APK existentes procedentes de ocho repositorios de parches; ayuda para el selector de archivos de Android y las dependencias opcionales de parches.
- [Validación y límites](docs/VALIDACION.md): las ejecuciones manuales de aceptación no garantizan los plazos del trabajo en segundo plano.

## 0.7.8 · Respaldo de las comprobaciones automáticas

- Activación voluntaria por repositorio desde Ajustes → Conexiones → Comprobaciones automáticas.
- Si pasan siete horas sin que se inicie una comprobación automática, Android puede solicitar una comprobación sin depender del PC. Conserva el horario nativo de seis horas.
- Evita solicitudes repetidas y compilaciones en curso. Respeta workflows pausados y no modifica perfiles ni firmas.
- Preparación guiada limitada al workflow y su indicador de compatibilidad, mediante un commit atómico sin sobrescribir cambios simultáneos.
- Estado diferenciado entre solicitud enviada y resultado de la compilación. No añade notificaciones ni permisos de Android.

## 0.7.7 · Fuentes y parches de tus apps

- Inventario automático de fuentes de las apps activas, con parches elegidos por app.
- Comparación entre fuentes estables y publicaciones verificadas; acceso al estado real del APK.
- Consulta al cambiar los perfiles y comprobación de fondo aproximadamente cada hora, sujeta a Android.
- Las apps pausadas o por preparar quedan fuera. No se modifican selecciones ni se añaden parches.
- Créditos visibles, capturas y dos vídeos reales de instalación y conexión con Obtainium.

## 0.7.5–0.7.6 · Compatibilidad

- Importación de PKCS12 modernos en Android antiguos y reconocimiento de firmas de APK en Android 9.
- Matriz de comprobaciones en Android 8, Android 9 y tableta Android 16.

## 0.7.4 · Beta de distribución

- APK de distribución sin modo de depuración.
- Clave de distribución propia y continuidad firmada desde la beta anterior.
- Verificación de conservación de datos y credencial cifrada durante la actualización en Android virtual.
- APK pública, SHA-256 y configuración de Obtainium en Releases.

## 0.7.3 · Beta

- Consulta de fuentes públicas que GitHub redirige después de un cambio de nombre, sin credenciales.
- Reconocimiento de firmas existentes en repositorios antiguos sin repetir la preparación.
- Publicación del código, documentación de uso, análisis de contenido público y compilación en CI.
- Retirada de diagnósticos y resultados personales de la copia pública.

## 0.7.0–0.7.2

- Lista compacta de apps, filtros y ficha por app.
- Consentimiento de seguimiento de cambios de Morphe por app.
- Comprobación del APK realmente instalado y progreso de preparación.

## 0.5–0.6

- Conexión de la carpeta de Morphe con permiso de lectura.
- Preparación guiada de repositorios y firma cifrada.
- Fuentes combinadas, ayuda, marca propia y navegación animada.
