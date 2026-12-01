# Cómo poner Evalúa Concursos en internet

Esta es la guía que seguí (y que hay que seguir) para publicar la plataforma con servidor y base de datos de verdad, usando el dominio propio. La versión de GitHub Pages es solo una demo: aquí todos comparten los mismos datos.

**Piezas:** Render (corre la app con Docker) · Neon (base PostgreSQL) · Cloudflare R2 (archivos) · Zoho Mail (correos) · Cloudflare DNS (dominio).

---

## 1. Base de datos en Neon

1. Crea un proyecto en Neon con PostgreSQL y elige la región más cercana a Render.
2. Copia los datos de conexión. Para Java, la dirección tiene esta forma:
   `jdbc:postgresql://<host-de-neon>/<base>?sslmode=require`
3. No hace falta crear tablas: al arrancar, Flyway aplica las migraciones de `src/main/resources/db/migration/`.

> Las migraciones no se editan nunca. Si cambia una entidad, se agrega un archivo nuevo (`V2__descripcion.sql`, `V3__...`). La prueba `MigracionesTest` falla si las tablas no coinciden con las entidades, así que avisa antes de llegar a producción.

## 2. Archivos en Cloudflare R2

1. En Cloudflare entra a **R2** y crea un bucket **privado** (por ejemplo `evalua-archivos`). No actives el acceso público: los archivos solo salen a través de la app, que revisa permisos.
2. Crea un token de API de R2 con permiso de lectura y escritura **solo para ese bucket**.
3. Guarda el ID de tu cuenta de Cloudflare, el nombre del bucket y las dos claves del token.

## 3. Correo con Zoho

1. Crea un buzón para la app, por ejemplo `no-responder@<tu-dominio>`. Es mejor que usar tu correo personal.
2. Si tu cuenta tiene verificación en dos pasos, genera una **contraseña de aplicación** para ese buzón.
3. En Cloudflare DNS agrega los registros que pide Zoho para que los correos **no caigan en spam**. Copia los valores exactos que te muestra el panel de Zoho:
   - **SPF** (TXT en `@`): el que indica Zoho; normalmente incluye `include:zohomail.com`.
   - **DKIM** (TXT): se genera en el panel de administración de Zoho, con su selector.
   - **DMARC** (TXT en `_dmarc`): para empezar, `v=DMARC1; p=none; rua=mailto:<tu-correo>`.
4. No toques los registros **MX** que ya puso Zoho.
5. Prueba mandando un correo a una cuenta de Gmail y otra de Outlook, y revisa que no lleguen a spam.

## 4. La app en Render

1. En Render: **New → Blueprint** y elige el repositorio. Render lee `render.yaml` y arma el servicio con Docker,
   la región (Virginia, la más cercana a Perú), el plan y el chequeo de salud `/actuator/health`.
2. Render te pide las variables marcadas como secretas. Llénalas (nunca se suben al repositorio):

| Variable | Valor |
|----------|-------|
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `APP_URL` | `https://app.<tu-dominio>` |
| `DB_URL` | la dirección `jdbc:postgresql://...` de Neon |
| `DB_USER` / `DB_PASSWORD` | usuario y clave de Neon |
| `MAIL_USER` / `MAIL_PASSWORD` | buzón de Zoho y su contraseña de aplicación |
| `R2_CUENTA` | ID de la cuenta de Cloudflare |
| `R2_BUCKET` | nombre del bucket |
| `R2_CLAVE_ACCESO` / `R2_CLAVE_SECRETA` | claves del token de R2 |
| `ADMIN_NOMBRE` | tu nombre |
| `ADMIN_CORREO` | tu correo de administrador |
| `ADMIN_CLAVE` | una clave de 12 caracteres o más (solo para el primer arranque) |

3. Despliega. En los registros (logs) debe aparecer «Administrador inicial creado».
4. Entra, **cambia tu contraseña** desde Configuración y **borra `ADMIN_CLAVE`** de las variables de Render.

> **Correo desde Render:** antes de lanzar, confirma que tu plan de Render permite conexiones SMTP salientes
> (puertos 465/587). Si no, los correos no saldrán: se arregla con un plan que lo permita o con un servicio
> de correo por API.

> En el plan gratuito, Render apaga la app si nadie la usa un rato, y la primera visita tarda unos segundos en despertarla. Para un concurso real conviene un plan pagado, al menos durante las fechas de inscripción y evaluación.

## 5. El dominio

1. En Render, en **Custom Domains**, agrega `app.<tu-dominio>`.
2. En Cloudflare DNS crea el **CNAME** `app` apuntando a la dirección que te da Render (`evalua-concursos.onrender.com`
   o la que te muestre).
3. Déjalo en **«Solo DNS» (nube gris)**, no en «Proxied» (nube naranja). Así Render emite el certificado HTTPS sin
   problemas y la app ve la IP real de cada persona para el tope de intentos. Si lo pones naranja, todos parecerían
   venir de las IP de Cloudflare.
4. Espera a que Render muestre el certificado HTTPS como activo.

## 6. Revisión antes de anunciarla

- [ ] `https://app.<tu-dominio>/actuator/health` responde `{"status":"UP"}`.
- [ ] El login **no** muestra los botones de cuentas de prueba.
- [ ] `https://app.<tu-dominio>/h2-console` no deja entrar.
- [ ] Me registro con un código de prueba: el correo de confirmación llega a la bandeja principal, no a spam.
- [ ] «Olvidé mi contraseña» manda el enlace por correo.
- [ ] Subo un PDF, reinicio el servicio en Render y el archivo sigue ahí (o sea, está en R2).
- [ ] En la política de privacidad aparece el correo de contacto.

## 7. Copias de seguridad

- **Base de datos:** Neon guarda historial para restaurar a un momento anterior. Revisa en tu plan cuántos días cubre. Además, antes de cada fase importante (por ejemplo, antes de cerrar un concurso), saca una copia manual:
  ```bash
  pg_dump "<cadena-de-conexion-de-neon>" > respaldo-AAAA-MM-DD.sql
  ```
  Guárdala fuera de Neon (por ejemplo, en tu Drive).
- **Archivos:** quedan en R2. Si quieres una copia extra, se puede sincronizar el bucket con otra herramienta compatible con S3.

## 8. Monitoreo

- **¿Está viva?** Configura un monitor gratuito (por ejemplo UptimeRobot) que consulte `/actuator/health` cada 5 minutos y te mande un correo si falla.
- **Errores:** los errores inesperados quedan en los logs de Render con el detalle. La persona solo ve «Ocurrió un problema inesperado».
- **Historial:** en Configuración, el administrador ve quién cambió qué y cuándo en toda la plataforma.
- **Librerías:** Dependabot abre un pull request cuando alguna dependencia tiene un arreglo de seguridad. Las pruebas de GitHub Actions deben pasar antes de aceptarlo.
