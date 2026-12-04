# Manual técnico — Evalúa Concursos

| Campo | Detalle |
|---|---|
| Proyecto | Evalúa Concursos — Plataforma de gestión y evaluación de concursos |
| Documento | Manual técnico (guía para desarrolladores) |
| Versión | 1.0.0 |
| Fecha | 1 de diciembre de 2026 |
| Repositorio | https://github.com/EDGARvilca/plataforma-concursos |
| Producción | https://concursos.cov.com.pe |

## Contenido

1. [Propósito y alcance](#1-propósito-y-alcance)
2. [Arquitectura](#2-arquitectura)
3. [Tecnologías y versiones](#3-tecnologías-y-versiones)
4. [Estructura del repositorio](#4-estructura-del-repositorio)
5. [Backend](#5-backend)
6. [Frontend](#6-frontend)
7. [Modelo de datos y migraciones](#7-modelo-de-datos-y-migraciones)
8. [Reglas de negocio](#8-reglas-de-negocio)
9. [Seguridad](#9-seguridad)
10. [Configuración y perfiles](#10-configuración-y-perfiles)
11. [Entorno de desarrollo](#11-entorno-de-desarrollo)
12. [Convenciones de código](#12-convenciones-de-código)
13. [Flujo de trabajo para hacer cambios](#13-flujo-de-trabajo-para-hacer-cambios)
14. [Pruebas](#14-pruebas)
15. [Integración y despliegue continuos](#15-integración-y-despliegue-continuos)
16. [Guías rápidas para cambios frecuentes](#16-guías-rápidas-para-cambios-frecuentes)
17. [Solución de problemas](#17-solución-de-problemas)

---

## 1. Propósito y alcance

Este manual está dirigido a quien vaya a mantener, corregir o ampliar el código de Evalúa Concursos. Explica cómo está construida la plataforma, qué reglas no se deben romper y cuál es el procedimiento para llevar un cambio desde la computadora del desarrollador hasta producción.

Documentos relacionados:

| Documento | Contenido |
|---|---|
| [README](../README.md) | Presentación general y arranque rápido |
| [Manual de instalación y despliegue](MANUAL_INSTALACION.md) | Requisitos e instalación en desarrollo y producción |
| [Documentación de la API](API.md) | Referencia de los 77 servicios REST y contrato OpenAPI |
| [Manual de usuario](MANUAL_USUARIO.md) | Uso de la plataforma por rol |

## 2. Arquitectura

La plataforma es una aplicación **cliente-servidor**:

- **Frontend:** aplicación de una sola página (SPA) en React. Se compila con Vite y, en producción, la sirve el mismo servidor Spring Boot como archivos estáticos.
- **Backend:** API REST en Spring Boot, organizada en capas: controladores → servicios → repositorios → base de datos.
- **Servicios externos en producción:** PostgreSQL (Neon), almacenamiento de archivos compatible con S3 (Cloudflare R2) y envío de correos por API (Brevo).

![Arquitectura de despliegue](imagenes/arquitectura.png)

Flujo de una petición típica:

1. El navegador llama a `/api/...` con la cookie de sesión y la cabecera `X-XSRF-TOKEN`.
2. Spring Security valida la sesión, el token CSRF y el rol exigido por la ruta.
3. El controlador valida la entrada y delega en un servicio.
4. El servicio aplica las reglas de negocio dentro de una transacción y usa los repositorios JPA.
5. La respuesta vuelve en JSON. Los errores se devuelven como `{"mensaje": "..."}` con el código HTTP correspondiente.

## 3. Tecnologías y versiones

| Capa | Tecnología | Versión |
|---|---|---|
| Lenguaje backend | Java (Eclipse Temurin) | 21 |
| Framework backend | Spring Boot (Web, Security, Data JPA, Validation, Mail, Actuator) | 3.3.5 |
| Migraciones | Flyway | incluida en Spring Boot 3.3 |
| Reportes | Apache POI (Excel) · OpenPDF (PDF) | 5.3.0 · 2.0.3 |
| Archivos en la nube | AWS SDK v2 (S3) contra Cloudflare R2 | 2.29.52 |
| Frontend | React · React Router · Bootstrap | 19 · 7 · 5.3 |
| Empaquetador | Vite | 8 |
| Pruebas | JUnit 5 + Spring Boot Test · Vitest | — · 5.1 |
| Base de datos | PostgreSQL (producción) · H2 y MySQL/MariaDB (desarrollo) | 15+ · — |
| Contenedor | Docker (imagen de tres etapas) | 24+ |

## 4. Estructura del repositorio

```text
plataforma-concursos/
├── src/main/java/com/concursos/plataforma/
│   ├── api/            Controladores REST, vistas (DTO de salida) y manejo de errores
│   ├── config/         Seguridad, datos de ejemplo, administrador inicial, reloj, rutas del frontend
│   ├── dto/            Objetos de datos para panel, ranking y archivos
│   ├── model/          Entidades JPA
│   ├── repository/     Repositorios Spring Data JPA
│   └── service/        Reglas de negocio
│       ├── almacen/    Almacenamiento de archivos (local o R2)
│       └── correo/     Envío de correos por la API de Brevo
├── src/main/resources/
│   ├── application.properties         Perfil por defecto (desarrollo con H2)
│   ├── application-mysql.properties   Perfil de desarrollo con MySQL/MariaDB
│   ├── application-prod.properties    Perfil de producción
│   └── db/migration/                  Migraciones Flyway (solo producción)
├── src/test/java/                     Pruebas del backend
├── frontend/
│   └── src/
│       ├── paginas/      Pantallas, agrupadas por rol (administrador, organizador, jurado, participante, autenticacion)
│       ├── componentes/  Componentes reutilizables
│       ├── contexto/     Sesión del usuario (ContextoSesion)
│       ├── servicios/    Cliente HTTP (api.js) y versión sin servidor (apiLocal.js)
│       ├── utilidades/   Formatos y preferencias
│       └── estilos/      Hoja de estilos propia
├── documentacion/        Manuales y contrato de la API
├── docs/                 Versión de demostración publicada en GitHub Pages (se genera, no se edita)
├── Dockerfile            Imagen de producción
├── render.yaml           Definición del servicio en Render
└── .github/              Integración continua y Dependabot
```

## 5. Backend

### 5.1 Capas

| Capa | Paquete | Responsabilidad | Regla |
|---|---|---|---|
| Controladores | `api` | Recibir la petición, validar la forma de los datos y devolver vistas | No contienen reglas de negocio |
| Servicios | `service` | Reglas de negocio, transacciones y auditoría | Toda regla vive aquí, nunca solo en el frontend |
| Repositorios | `repository` | Consultas a la base de datos | Solo acceso a datos |
| Entidades | `model` | Tablas de la base de datos | Se mapean con JPA |

### 5.2 Controladores

| Controlador | Ruta base | Rol |
|---|---|---|
| `ControladorAutenticacion` | `/api/autenticacion` | Público / usuario con sesión |
| `ControladorAdministracion` | `/api/administracion` | Administrador |
| `ControladorConcursos` | `/api/concursos` | Administrador, organizador |
| `ControladorInvitaciones` | `/api/concursos/{id}/invitacion` | Administrador, organizador |
| `ControladorProyectos` | `/api/proyectos` | Administrador, organizador |
| `ControladorResultados` | `/api/resultados` | Administrador, organizador |
| `ControladorPanel` | `/api/panel` | Administrador, organizador |
| `ControladorJurado` | `/api/jurado` | Jurado |
| `ControladorParticipante` | `/api/participante` | Participante |

`ManejadorErrores` traduce las excepciones a respuestas HTTP (ver sección 9.3 de la [documentación de la API](API.md)).

### 5.3 Servicios principales

| Servicio | Responsabilidad |
|---|---|
| `CompetitionService` | Concursos, categorías, rúbrica, asignaciones y cambios de fase |
| `ReglasDeFase` | Qué se permite en cada fase y qué transiciones son válidas |
| `EvaluationService` | Borradores, envío de evaluaciones y cálculo del avance |
| `ReportService` | Ranking con desempate y exportación a Excel y PDF |
| `ParticipationService` | Registro de proyectos y seguimiento del participante |
| `ServicioInvitaciones` | Código del concurso, condiciones, cupos e invitación de participantes |
| `ServicioCuentasInvitadas` | Invitación de personal (correo o Excel) y activación de cuentas |
| `ServicioEnlaces` | Enlaces seguros de un solo uso (solo se guarda su hash SHA-256) |
| `ServicioVerificacionCorreo` / `ServicioRecuperacionClave` | Confirmación de correo y recuperación de contraseña |
| `ServicioCorreo` | Cola de envío; elige Brevo, SMTP o consola según la configuración |
| `ServicioAuditoria` | Registro de acciones en `registros_auditoria` |
| `LimitadorIntentos` | Tope de intentos por IP y por cuenta |
| `FileStorageService` | Valida archivos (extensión, firma real, 25 MB) y los delega a `AlmacenArchivos` |
| `AdminService` | Usuarios e instituciones |

### 5.4 Puntos de extensión

- **Almacenamiento:** la interfaz `AlmacenArchivos` tiene dos implementaciones, `AlmacenLocal` y `AlmacenR2`. Se elige con `app.storage.tipo` (`local` o `r2`).
- **Correo:** `ServicioCorreo` usa Brevo si existe `app.correo.brevo-clave`; si no, SMTP si existe `spring.mail.host`; si no, escribe el correo en la consola (útil en desarrollo).

## 6. Frontend

- **Rutas:** se definen en `frontend/src/App.jsx`. Cada pantalla se carga solo cuando se abre (carga diferida). `RutaProtegida` impide entrar a una ruta sin el rol adecuado.
- **Sesión:** `contexto/ContextoSesion.jsx` guarda el usuario actual; `servicios/api.js` envía la cookie y la cabecera `X-XSRF-TOKEN` en cada petición.
- **Dos modos de compilación:**

| Comando | Destino | Uso |
|---|---|---|
| `npm run build` | `src/main/resources/static` | Versión con servidor (la que va a producción) |
| `npm run build:web` | `docs/` | Demostración sin servidor en GitHub Pages; usa `apiLocal.js`, que imita la API en el navegador |

> `apiLocal.js` debe respetar las mismas reglas que el backend. Si cambia una regla en un servicio Java, se cambia también ahí y se actualiza `apiLocal.test.js`.

## 7. Modelo de datos y migraciones

El esquema tiene 13 tablas:

| Tabla | Contenido |
|---|---|
| `app_users` | Usuarios, rol, estado e institución |
| `institutions` | Instituciones (para detectar conflictos de interés) |
| `competitions` | Concursos y su fase |
| `categories` | Categorías de cada concurso |
| `rubric_criteria` | Criterios de la rúbrica (puntaje máximo y peso) |
| `submissions` | Proyectos inscritos y su archivo |
| `judge_assignments` | Jurado asignado a cada proyecto |
| `evaluations` | Evaluación de cada asignación (borrador o enviada) |
| `evaluation_scores` | Puntaje por criterio |
| `invitaciones_concurso` | Código de inscripción y sus condiciones |
| `accesos_concurso` | Inscripción de un participante en un concurso |
| `enlaces_seguros` | Enlaces de un solo uso (confirmación, activación, recuperación) |
| `registros_auditoria` | Historial de acciones |

**Reglas de migraciones (obligatorias):**

1. En producción el esquema lo crea Flyway con `src/main/resources/db/migration/V1__esquema_inicial.sql` (`ddl-auto=validate`).
2. **La V1 nunca se edita.** Todo cambio de esquema va en un archivo nuevo: `V2__descripcion.sql`, `V3__...`.
3. Al agregar o cambiar una entidad, se escribe la migración correspondiente en SQL de PostgreSQL. La prueba `MigracionesTest` falla si las tablas no coinciden con las entidades.
4. En desarrollo (H2 o MySQL) Hibernate actualiza el esquema solo (`ddl-auto=update`) y Flyway está apagado.

## 8. Reglas de negocio

| Regla | Dónde se aplica |
|---|---|
| Fases en orden: Borrador → Inscripciones abiertas → En evaluación → Cerrado. Solo el administrador reabre un concurso cerrado. | `ReglasDeFase` |
| Para pasar a evaluación: rúbrica al 100 %, al menos un proyecto y el mínimo de jurados por proyecto. | `ReglasDeFase` |
| La rúbrica solo se edita antes de la evaluación. | `CompetitionService` |
| El jurado solo califica en fase de evaluación; una evaluación enviada no se modifica. | `EvaluationService` |
| No se asigna un jurado de la misma institución que el proyecto o el participante. | `CompetitionService` |
| Puntaje por jurado: `Σ((puntaje / máximo) × peso) / Σ pesos × 100`. El ranking promedia los jurados que enviaron. | `ReportService` |
| Desempate: mejor promedio en el criterio de mayor peso, luego el siguiente; si persiste, comparten puesto (1.º, 2.º, 2.º, 4.º). | `ReportService` |
| Cuentas sin confirmar en 48 horas se eliminan y liberan su cupo. | `ServicioInvitaciones` (tarea programada) |
| Archivos: PDF, Word, PowerPoint, Excel o ZIP de hasta 25 MB, validados por su firma interna. | `FileStorageService` |

## 9. Seguridad

- Contraseñas con **BCrypt**.
- Sesión con cookie `Secure`, `HttpOnly` y `SameSite=Lax` en producción; protección **CSRF** con cookie `XSRF-TOKEN` y cabecera `X-XSRF-TOKEN`.
- Autorización por rol en `SecurityConfig` (por ruta) y por propiedad en los servicios (un jurado solo accede a sus asignaciones; un participante solo a sus concursos).
- `LimitadorIntentos` limita inicio de sesión, registro y recuperación por IP y por cuenta (responde 429).
- Enlaces por correo de un solo uso, con vencimiento, guardados como hash SHA-256.
- En producción: sin cuentas de prueba, consola H2 apagada, `/actuator` cerrado salvo `/actuator/health`, `server.forward-headers-strategy=native` para obtener la IP real detrás del proxy de Render.
- **Secretos:** nunca se suben al repositorio. Van como variables de entorno en Render (ver el [manual de instalación](MANUAL_INSTALACION.md)).

## 10. Configuración y perfiles

| Perfil | Archivo | Base de datos | Archivos | Correo | Cuentas de prueba |
|---|---|---|---|---|---|
| por defecto | `application.properties` | H2 en `./data` | Carpeta local | Consola | Sí |
| `mysql` | `application-mysql.properties` | MySQL/MariaDB `evalua_concursos` | Carpeta local | Consola | Sí |
| `prod` | `application-prod.properties` | PostgreSQL (Neon) con Flyway | Cloudflare R2 | Brevo | No |

## 11. Entorno de desarrollo

Requisitos: JDK 21, Node.js 20 o superior, Git. Los pasos completos están en el [manual de instalación](MANUAL_INSTALACION.md#3-instalación-en-desarrollo). Resumen:

```bash
git clone https://github.com/EDGARvilca/plataforma-concursos.git
cd plataforma-concursos
cd frontend && npm install && npm run build && cd ..
./mvnw spring-boot:run          # http://localhost:8080
```

Para trabajar solo en la interfaz con recarga automática:

```bash
cd frontend
npm run dev                     # http://localhost:5173 (redirige /api al puerto 8080)
```

## 12. Convenciones de código

- **Idioma:** las clases, métodos, variables, componentes y comentarios nuevos se escriben en español. Algunas entidades heredadas conservan nombres en inglés (`Competition`, `Submission`); no se renombran para no romper el esquema.
- **Comentarios:** breves, explican el porqué y no el qué.
- **Backend:** la lógica va en servicios; los controladores solo validan y delegan. Toda regla nueva se valida en el servidor aunque el frontend también la muestre.
- **Frontend:** componentes funcionales con hooks; una pantalla por archivo dentro de `paginas/<rol>/`; piezas reutilizables en `componentes/`.
- **Mensajes al usuario:** claros y en español, sin detalles técnicos.
- **Commits:** mensaje breve en español que describa el cambio.

## 13. Flujo de trabajo para hacer cambios

1. Actualizar la rama principal: `git pull origin main`.
2. Crear una rama para el cambio: `git checkout -b mejora/nombre-del-cambio`.
3. Programar el cambio y sus pruebas.
4. Ejecutar todas las pruebas: `./mvnw test` y `cd frontend && npm test`.
5. Si se cambió la API, revisar el diff de `documentacion/api/openapi.json` (se regenera con las pruebas) y actualizar `documentacion/API.md`.
6. Si se cambió una regla, actualizar también `frontend/src/servicios/apiLocal.js`.
7. Subir la rama y abrir un *pull request* hacia `main`. GitHub Actions ejecuta las pruebas.
8. Al fusionar a `main`, Render despliega automáticamente. Verificar en el panel de Render que el despliegue quede **Live** y que `/actuator/health` responda `{"status":"UP"}`.

## 14. Pruebas

| Conjunto | Herramienta | Cantidad | Comando |
|---|---|---|---|
| Backend (unitarias e integración) | JUnit 5, Spring Boot Test, Spring Security Test | 74 | `./mvnw test` |
| Frontend | Vitest | 13 | `cd frontend && npm test` |

Pruebas destacadas:

| Prueba | Qué protege |
|---|---|
| `ReglasDeFaseTest` | Transiciones de fase y requisitos para evaluar |
| `RankingYEvaluacionTest` | Puntaje ponderado, desempate y bloqueo de evaluaciones enviadas |
| `ArchivosYConflictosTest` | Validación de archivos y conflictos de interés |
| `SeguridadTest` | Acceso por rol a cada zona de la API |
| `MigracionesTest` | Que la migración V1 coincida con las entidades |
| `ArranqueConR2Test` | Que la aplicación arranque con almacenamiento R2 |
| `GeneradorOpenApiTest` | Genera `documentacion/api/openapi.json` y `openapi.yaml` |
| `apiLocal.test.js` | Que la demostración sin servidor respete las reglas del backend |

Toda corrección de un error debe venir con una prueba que lo reproduzca.

## 15. Integración y despliegue continuos

| Etapa | Herramienta | Disparador | Qué hace |
|---|---|---|---|
| Integración continua | GitHub Actions (`.github/workflows/pruebas.yml`) | `push` a `main` y *pull requests* | Pruebas del backend, pruebas del frontend, `npm audit` y compilación de ambas versiones |
| Dependencias | Dependabot (`.github/dependabot.yml`) | Automático | Propone actualizaciones de librerías |
| Despliegue | Render (`render.yaml` + `Dockerfile`) | `push` a `main` | Construye la imagen Docker y la publica |
| Reversión | Render → *Deploys* → *Rollback* | Manual | Vuelve a una versión anterior |

## 16. Guías rápidas para cambios frecuentes

**Agregar un endpoint**
1. Agregar el método en el controlador de su zona (respeta la regla de roles de `SecurityConfig`).
2. Implementar la lógica en el servicio y registrar la acción en `ServicioAuditoria` si modifica datos importantes.
3. Escribir la prueba y ejecutar `./mvnw test` (actualiza `openapi.json`).
4. Documentarlo en `documentacion/API.md`.

**Agregar un campo a una tabla**
1. Agregar el atributo en la entidad de `model/`.
2. Crear `V2__agrega_campo_x.sql` (o el número siguiente) con el `ALTER TABLE` para PostgreSQL.
3. Ejecutar `./mvnw test`: `MigracionesTest` confirma que el esquema coincide.

**Agregar una pantalla**
1. Crear el componente en `frontend/src/paginas/<rol>/`.
2. Registrar la ruta en `App.jsx` dentro de la `RutaProtegida` del rol.
3. Si usa un endpoint nuevo, agregar su equivalente en `apiLocal.js` para la demostración.

## 17. Solución de problemas

| Síntoma | Causa probable | Solución |
|---|---|---|
| `npm install` falla con `edgesOut` | Error conocido de npm 10.9 con dependencias opcionales | El proyecto incluye `frontend/.npmrc` con `legacy-peer-deps`; usar `npm ci` |
| La app arranca pero muestra una página en blanco | No se compiló el frontend | `cd frontend && npm run build` y reiniciar el backend |
| En producción falla Flyway al arrancar | Se editó la V1 o falta una migración | Restaurar la V1 y crear una migración nueva |
| Los correos no llegan en desarrollo | Comportamiento esperado: salen en la consola | Revisar la consola del backend |
| En producción el log dice «solo en la consola» | Faltan `BREVO_CLAVE` o `CORREO_REMITENTE` | Configurarlas en Render |
| La primera visita en producción tarda cerca de un minuto | El plan gratuito de Render apaga la app sin uso | Esperar o usar un plan pagado |
| Error 403 en peticiones POST/PUT desde otra herramienta | Falta la cabecera `X-XSRF-TOKEN` | Leer la cookie `XSRF-TOKEN` y enviarla en la cabecera |
