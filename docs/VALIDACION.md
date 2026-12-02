# Validación y alcance

La beta local 0.7.3 pasó 15 comprobaciones de fuentes públicas y 12 de estado inicial en Android 17 físico. El asistente conservado desde 0.7.2 pasó otras 16 comprobaciones de interfaz y una revisión con configuración existente.

También se verificó un reinicio real: tras el desbloqueo local y la recuperación de la conexión, Android ejecutó una nueva lectura de la carpeta de Morphe sin abrir Manager ni forzar la tarea. Auditorías posteriores confirmaron acceso al repositorio, permiso de carpeta de solo lectura, perfiles, estados, seguimiento y apariencia. Esto no demuestra recuperación en frío en todas las redes.

Versiones anteriores probaron un cambio de selección en Morphe, su detección en segundo plano conservando una pausa, la compilación en GitHub y la actualización de una app abierta de prueba mediante Obtainium. No certifica todas las fuentes ni el efecto semántico de cada parche.

La versión pública elimina diagnósticos y registros de campo particulares. Conserva pruebas con fixtures y corrige una referencia documental a la licencia dentro de la plantilla del motor; la licencia del proyecto es MIT. La compilación de esta copia pública se comprueba por separado en CI. Los resultados de la beta instalada no se presentan como una prueba de cada compilación posterior.

Los informes personales, nombres de repositorios privados, inventarios del dispositivo, claves y credenciales no se publican. Lint conserva avisos existentes de internacionalización, preferencias y accesibilidad; no se presenta como libre de avisos. Falta preparar la firma y APK pública de distribución.
