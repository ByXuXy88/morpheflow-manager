# Revisión de actualizaciones

El motor crea una propuesta por perfil cuando cambia la selección aplicada al APK. La aceptación se vincula al SHA del candidato firmado, a su identidad y a la comparación exacta. La publicación y el APK que ve Obtainium quedan retenidos mientras la decisión esté pendiente o sea «Conservar mi versión».

En Manager, abre **Revisión de actualizaciones**. La bandeja conserva una copia local para consultas sin conexión o con las notificaciones desactivadas. El aviso de Android abre la propuesta exacta. El sistema revisa el repositorio privado cada hora en segundo plano, sujeto a la planificación de Android. También se puede actualizar la bandeja manualmente.

La app verifica el paquete, la versión, el certificado y el SHA del APK local antes de atribuirle los parches de una publicación con informe efectivo. Si no puede comprobarlos, identifica la referencia utilizada. Una publicación antigua que solo registra la selección declarada se presenta como referencia histórica. Un primer candidato con referencia desconocida requiere una decisión explícita.

El motor mantiene las comprobaciones normales de firma, identidad, versión y aplicación de parches. Las equivalencias de nombre requieren evidencia. Las listas de versiones explícitas del catálogo permiten distinguir incompatibilidad de deselección. Una ausencia en el catálogo filtrado se muestra como tal. Solo una retirada con evidencia se identifica como retirada del catálogo. Los fallos de lectura o descarga detienen el flujo existente.

Las decisiones se guardan en el repositorio privado. El ciclo siguiente solo aplica una decisión si vuelve a producir el mismo candidato exacto. Los cambios de contenido generan otra propuesta. La necesidad de revisión se aplica de forma global a los perfiles del motor instalado.

## Comprobaciones

- Motor: `node --test test/*.test.mjs`.
- Android: `gradlew :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug`.
- Prueba de interfaz preparada en `PatchReviewUiChecks`, con el parámetro de instrumentación `patch_review_ui`. Su ejecución y las capturas requieren que la compilación de pruebas esté disponible en un Android de QA.
