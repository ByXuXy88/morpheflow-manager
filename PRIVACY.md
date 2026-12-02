# Privacidad

MorpheFlow Manager no incorpora analítica ni una cuenta propia. Contacta con GitHub y con las fuentes que configures para realizar el flujo solicitado. La automatización de GitHub contacta con los proveedores de originales y parches necesarios para tus apps.

La credencial de GitHub se cifra con Android Keystore y se vincula al repositorio. Las pantallas privadas protegen sus capturas. Las copias de configuración excluyen credenciales y claves. No publiques tokens, contraseñas, copias completas de Morphe ni almacenes de firma.

La carpeta de Morphe se concede mediante el selector de Android con permiso de lectura. Solo se procesan selecciones; se ignoran los ajustes y no se abren las claves .p12. Puedes revocar el permiso. El consentimiento de seguimiento se gestiona por app.

La clave que elijas importar para firmar se procesa temporalmente en memoria y se envía cifrada a los secretos de GitHub Actions. Durante una compilación, Actions la utiliza temporalmente para firmar. Tú controlas el repositorio y sus accesos. La copia automática de Android está desactivada para Manager.
