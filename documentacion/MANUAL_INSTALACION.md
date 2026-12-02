# Manual de instalación y despliegue — Evalúa Concursos

| Campo | Detalle |
|---|---|
| Proyecto | Evalúa Concursos — Plataforma de gestión y evaluación de concursos |
| Documento | Manual de instalación y despliegue |
| Versión | 1.0.0 |
| Fecha | 1 de diciembre de 2026 |
| Entorno de producción | https://concursos.cov.com.pe |

## Contenido

1. [Introducción](#1-introducción)
2. [Requisitos](#2-requisitos)
3. [Instalación en desarrollo](#3-instalación-en-desarrollo)
4. [Instalación en producción](#4-instalación-en-producción)
5. [Verificación posterior a la instalación](#5-verificación-posterior-a-la-instalación)
6. [Instalación alternativa con Docker](#6-instalación-alternativa-con-docker)
7. [Actualización y reversión](#7-actualización-y-reversión)
8. [Copias de seguridad](#8-copias-de-seguridad)
9. [Monitoreo](#9-monitoreo)
10. [Problemas frecuentes](#10-problemas-frecuentes)

---

## 1. Introducción

Este manual describe cómo instalar Evalúa Concursos en una computadora de desarrollo y cómo desplegarla en producción. La arquitectura de producción usa los siguientes servicios:

| Componente | Servicio | Función |
|---|---|---|
| Aplicación | Render (contenedor Docker) | Ejecuta Spring Boot y sirve la interfaz React |
| Base de datos | Neon (PostgreSQL) | Información de la plataforma; esquema creado con Flyway |
| Archivos | Cloudflare R2 | Bases de concursos y archivos de proyectos (bucket privado) |
| Correo | Brevo (API HTTPS) | Confirmaciones, invitaciones y recuperación de contraseña |
| Dominio | Cloudflare DNS | Dominio propio y autenticación del correo |

> El plan gratuito de Render bloquea el envío por SMTP (puertos 25, 465 y 587). Por eso los correos automáticos salen por la API de Brevo. El correo institucional del dominio (por ejemplo, Zoho) no se modifica.

## 2. Requisitos

### 2.1 Hardware

| Equipo | Mínimo | Recomendado |
|---|---|---|
| Servidor de la aplicación | Render plan gratuito: 512 MB de RAM y 0,1 CPU (se suspende sin uso) | Plan pagado con 1 CPU y 2 GB de RAM durante inscripción y evaluación |
| Servidor propio (alternativa) | 1 vCPU, 1 GB de RAM, 10 GB de disco | 2 vCPU, 2 GB de RAM, 20 GB de disco |
| Base de datos | Neon plan gratuito (0,5 GB) | Plan pagado si crece el volumen |
| Almacenamiento de archivos | Cloudflare R2 plan gratuito (10 GB) | Ampliar según el volumen de proyectos |
| Computadora de desarrollo | 4 núcleos, 8 GB de RAM, 5 GB libres | 16 GB de RAM y disco SSD |
| Usuario final | Navegador actualizado e internet de 2 Mbps | 10 Mbps para subir archivos grandes |

### 2.2 Software

| Software | Versión | Uso |
|---|---|---|
| Java (JDK) | 21 (Eclipse Temurin) | Compilar y ejecutar el backend |
| Maven | 3.9 (incluido con `mvnw`) | Compilar el backend |
| Node.js y npm | Node 20 o superior, npm 10 | Compilar el frontend |
| Git | 2.40 o superior | Obtener el código |
| PostgreSQL | 15 o superior | Base de datos de producción |
| MySQL / MariaDB | MySQL 8 o MariaDB 10.4 (opcional) | Base de datos de desarrollo alternativa |
| Docker | 24 o superior (opcional) | Servidor propio |
| Navegador | Chrome, Edge, Firefox o Safari actualizados | Uso de la plataforma |

### 2.3 Contenido y cuentas

- Cuentas en GitHub, Render, Neon, Cloudflare y Brevo.
- Un dominio propio con acceso a su DNS.
- Datos del primer administrador: nombre, correo y contraseña temporal de 12 caracteres o más.
- Datos del responsable y correo de contacto para la política de privacidad.
- Contenido de cada concurso: bases en PDF, categorías, criterios de la rúbrica (pesos que sumen 100 %) y listas de jurados y participantes en Excel o CSV (hasta 500 filas por archivo).

### 2.4 Variables de entorno (producción)

Se configuran en el proveedor; **nunca se suben al repositorio**.

| Variable | Obligatoria | Descripción |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | Sí | Debe valer `prod` |
| `APP_URL` | Sí | URL pública, por ejemplo `https://concursos.cov.com.pe` |
| `DB_URL` | Sí | `jdbc:postgresql://<host>/<base>?sslmode=require` |
| `DB_USER` / `DB_PASSWORD` | Sí | Usuario y contraseña de PostgreSQL |
| `CORREO_REMITENTE` | Sí | Remitente verificado en Brevo |
| `BREVO_CLAVE` | Sí | Clave API de Brevo |
| `R2_CUENTA` | Sí | ID de la cuenta de Cloudflare |
| `R2_BUCKET` | Sí | Nombre del bucket |
| `R2_CLAVE_ACCESO` / `R2_CLAVE_SECRETA` | Sí | Claves del token de R2 |
| `ADMIN_NOMBRE` / `ADMIN_CORREO` | Primer arranque | Datos del primer administrador |
| `ADMIN_CLAVE` | Primer arranque | Contraseña temporal; se borra después del primer ingreso |
| `PORT` | No | Puerto HTTP; Render lo asigna automáticamente |

## 3. Instalación en desarrollo

1. Instalar JDK 21, Node.js 20 o superior y Git.
2. Clonar el repositorio:
   ```bash
   git clone https://github.com/EDGARvilca/plataforma-concursos.git
   cd plataforma-concursos
   ```
3. Compilar el frontend (el resultado queda en `src/main/resources/static`):
   ```bash
   cd frontend
   npm install
   npm run build
   cd ..
   ```
4. Iniciar el backend (perfil por defecto: H2 en la carpeta `data/`, archivos en `data/uploads`, correos en la consola y datos de ejemplo):
   ```bash
   ./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
   ```
5. Abrir http://localhost:8080 e ingresar con una cuenta de prueba (solo existen en desarrollo):

   | Rol | Correo | Contraseña |
   |---|---|---|
   | Administrador | admin@demo.pe | Admin123* |
   | Organizador | organizador@demo.pe | Org123* |
   | Jurado | jurado@demo.pe | Jurado123* |
   | Participante | participante@demo.pe | Part123* |

6. **Opcional — MySQL/MariaDB:** crear la base `evalua_concursos` y arrancar con el perfil `mysql` (usuario `root` sin clave por defecto; se cambia con `DB_USER` y `DB_PASSWORD`):
   ```bash
   ./mvnw spring-boot:run -Dspring-boot.run.profiles=mysql
   ```
7. **Opcional — interfaz con recarga automática:**
   ```bash
   cd frontend
   npm run dev                   # http://localhost:5173
   ```
8. Ejecutar las pruebas:
   ```bash
   ./mvnw test
   cd frontend && npm test
   ```

## 4. Instalación en producción

### 4.1 Base de datos en Neon

1. Crear un proyecto PostgreSQL en la región más cercana a Render (Estados Unidos, este).
2. Copiar los datos de la **conexión directa** (no la del *pooler*) y armar `DB_URL`:
   `jdbc:postgresql://<host>/<base>?sslmode=require`
3. No crear tablas: Flyway aplica `db/migration/V1__esquema_inicial.sql` en el primer arranque.

### 4.2 Archivos en Cloudflare R2

1. En Cloudflare → **R2**, crear un bucket **privado**. No activar el acceso público.
2. Crear un token de API de R2 con permiso **Object Read & Write** limitado a ese bucket.
3. Anotar el ID de la cuenta, el nombre del bucket y las dos claves del token.

### 4.3 Correo con Brevo

1. En Brevo → **Remitentes, dominios e IP → Dominios**, agregar el dominio de envío. Recomendamos un subdominio (por ejemplo, `avisos.<dominio>`) para no interferir con el correo institucional.
2. Copiar en Cloudflare DNS los registros que indica Brevo: código de verificación (TXT), DKIM (dos CNAME) y DMARC (TXT). **No modificar los registros MX existentes.**
3. Esperar a que el dominio aparezca como autenticado y crear el remitente, por ejemplo `no-responder@avisos.<dominio>`.
4. En **SMTP y API → Claves API**, generar una clave API.
5. El plan gratuito permite unos 300 correos al día.

### 4.4 Aplicación en Render

1. En Render → **New → Blueprint**, conectar el repositorio. Render lee `render.yaml`: servicio Docker, región Virginia, plan y chequeo de salud en `/actuator/health`.
2. Completar las variables de la sección 2.4.
3. Confirmar. Render construye la imagen en tres etapas (frontend con Node 20, backend con Maven, imagen final con Java 21 JRE y usuario sin privilegios) y la publica.
4. En **Logs**, verificar estos mensajes:
   - `Correos de la plataforma: por Brevo, como no-responder@...`
   - `Administrador inicial creado: ...`

### 4.5 Dominio propio

1. En Render → **Settings → Custom Domains**, agregar el subdominio (por ejemplo, `concursos.<dominio>`).
2. En Cloudflare DNS, crear un registro **CNAME** con nombre `concursos` y destino `evalua-concursos.onrender.com` (o el que indique Render).
3. Dejar el registro en modo **Solo DNS** (nube gris). Con el proxy activo, Render no emitiría el certificado y la aplicación no vería la IP real de los usuarios.
4. Volver a Render, pulsar **Verify** y esperar a que el certificado aparezca como **Certificate Issued**.

### 4.6 Primer ingreso

1. Entrar con `ADMIN_CORREO` y `ADMIN_CLAVE`.
2. Cambiar la contraseña en **Configuración**.
3. Borrar la variable `ADMIN_CLAVE` en Render.
4. Completar el correo de contacto de la política de privacidad.

## 5. Verificación posterior a la instalación

| # | Verificación | Resultado esperado |
|---|---|---|
| 1 | `GET https://<dominio>/actuator/health` | `{"status":"UP"}` |
| 2 | Pantalla de inicio de sesión | Sin botones de cuentas de prueba |
| 3 | `https://<dominio>/h2-console` | Acceso denegado |
| 4 | Registro de prueba con un código de concurso | El correo de confirmación llega a la bandeja principal |
| 5 | «Olvidé mi contraseña» | Llega el enlace por correo |
| 6 | Subir un PDF, reiniciar el servicio y descargarlo | El archivo sigue disponible (está en R2) |
| 7 | Política de privacidad | Muestra el correo de contacto |

## 6. Instalación alternativa con Docker

Para un servidor propio, crear un archivo `produccion.env` con las variables de la sección 2.4 y ejecutar:

```bash
docker build -t evalua-concursos .
docker run -d --name evalua -p 8080:8080 --env-file produccion.env --restart unless-stopped evalua-concursos
```

Delante del contenedor debe ir un proxy con HTTPS (por ejemplo, Nginx o Caddy) que envíe las cabeceras `X-Forwarded-*`.

## 7. Actualización y reversión

- **Actualizar:** cada `push` a la rama `main` dispara un nuevo despliegue en Render. GitHub Actions ejecuta las pruebas en paralelo; antes de fusionar, confirmar que estén en verde.
- **Cambios de base de datos:** solo con migraciones nuevas (`V2__...`, `V3__...`). La V1 no se edita nunca.
- **Revertir:** Render → **Deploys** → elegir el despliegue anterior → **Rollback**. Si la versión nueva incluía una migración, evaluar antes si la versión anterior es compatible con el esquema.

## 8. Copias de seguridad

- **Base de datos:** Neon conserva historial para restaurar a un momento anterior (según el plan). Además, antes de cada cambio de fase importante, sacar una copia manual y guardarla fuera de Neon:
  ```bash
  pg_dump "<cadena-de-conexión-de-neon>" > respaldo-AAAA-MM-DD.sql
  ```
- **Restaurar:**
  ```bash
  psql "<cadena-de-conexión>" < respaldo-AAAA-MM-DD.sql
  ```
- **Archivos:** quedan en R2. Para una copia adicional, sincronizar el bucket con una herramienta compatible con S3.

## 9. Monitoreo

| Aspecto | Herramienta | Configuración |
|---|---|---|
| Disponibilidad | Monitor externo (por ejemplo, UptimeRobot) | Consultar `/actuator/health` cada 5 minutos y avisar por correo |
| Errores | Logs de Render | El detalle técnico queda en el log; el usuario solo ve «Ocurrió un problema inesperado» |
| Auditoría | Historial de la plataforma | El administrador ve quién cambió qué y cuándo |
| Dependencias | Dependabot + GitHub Actions | Revisar y aceptar actualizaciones que pasen las pruebas |

## 10. Problemas frecuentes

| Síntoma | Causa probable | Solución |
|---|---|---|
| El despliegue falla en `npm ci` | El `package-lock.json` no coincide con `package.json` | Ejecutar `npm install` localmente, confirmar el lock y volver a subir |
| La app no arranca: error de Flyway | Migración editada o faltante | Restaurar la V1 y agregar una migración nueva |
| La app no arranca: error de conexión a la base | `DB_URL`, usuario o clave incorrectos | Revisar las variables; usar la conexión directa con `sslmode=require` |
| El log dice «Correos… solo en la consola» | Faltan `BREVO_CLAVE` o `CORREO_REMITENTE` | Configurarlas y reiniciar |
| Los correos llegan a spam | Dominio no autenticado | Revisar DKIM y DMARC en Brevo y Cloudflare |
| El dominio no obtiene certificado | Registro con proxy activo (nube naranja) | Cambiarlo a «Solo DNS» y volver a verificar |
| La primera visita tarda cerca de un minuto | Plan gratuito de Render suspendido | Esperar o contratar un plan pagado |
