# Cómo poner Evalúa Concursos en internet

Esta es la guía que seguí (y que hay que seguir) para publicar la plataforma con servidor y base de datos de verdad, usando el dominio propio. La versión de GitHub Pages es solo una demo: aquí todos comparten los mismos datos.

**Piezas:** Render (corre la app con Docker) · Neon (base PostgreSQL) · Cloudflare R2 (archivos) · Brevo (correos automáticos) · Cloudflare DNS (dominio). Tu correo personal sigue en Zoho.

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

## 3. Correos con Brevo (Zoho sigue igual)

El plan gratuito de Render **bloquea el envío por SMTP** (puertos 25, 465 y 587), así que los correos automáticos
de la plataforma salen por **Brevo**, que envía por HTTPS. Zoho no cambia: sigue recibiendo y enviando tu correo personal.

1. En Brevo, agrega tu dominio en **Remitentes, dominios e IP → Dominios** y elige verificarlo con Cloudflare
   (o copia los registros a mano).
2. En Cloudflare DNS agrega lo que pida Brevo:
   - **Código de verificación** de Brevo (TXT).
   - **DKIM** de Brevo (su propio nombre; no choca con el DKIM de Zoho).
   - **SPF:** solo puede haber **un** registro SPF. Edita el que ya tienes de Zoho y agrega el de Brevo, por ejemplo
     `v=spf1 include:zohomail.com include:spf.brevo.com ~all` (usa los valores exactos de cada panel).
   - **DMARC:** si ya tienes uno, déjalo; si no, `v=DMARC1; p=none; rua=mailto:<tu-correo>`.
   - **No toques los registros MX** (son de Zoho).
3. Crea el remitente `no-responder@<tu-dominio>` en Brevo.
4. Genera una **clave API** en Brevo (SMTP y API → Claves API). Es secreta: va solo en Render.
5. El plan gratuito de Brevo permite unos 300 correos al día; si importas más invitados que eso en un día,
   el resto sale al día siguiente cuando los reenvíes.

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
| `CORREO_REMITENTE` | `no-responder@<tu-dominio>` (verificado en Brevo) |
| `BREVO_CLAVE` | clave API de Brevo |
| `R2_CUENTA` | ID de la cuenta de Cloudflare |
| `R2_BUCKET` | nombre del bucket |
| `R2_CLAVE_ACCESO` / `R2_CLAVE_SECRETA` | claves del token de R2 |
| `ADMIN_NOMBRE` | tu nombre |
| `ADMIN_CORREO` | tu correo de administrador |
| `ADMIN_CLAVE` | una clave de 12 caracteres o más (solo para el primer arranque) |

3. Despliega. En los registros (logs) debe aparecer «Administrador inicial creado».
4. Entra, **cambia tu contraseña** desde Configuración y **borra `ADMIN_CLAVE`** de las variables de Render.

> **Correo:** en el registro de arranque debe salir «Correos de la plataforma: por Brevo, como no-responder@…».
> Si dice «solo en la consola», falta `BREVO_CLAVE` o `CORREO_REMITENTE`.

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
