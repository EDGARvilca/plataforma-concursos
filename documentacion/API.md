# Documentación de la API — Evalúa Concursos

| Campo | Detalle |
|---|---|
| Proyecto | Evalúa Concursos — Plataforma de gestión y evaluación de concursos |
| Documento | Referencia de la API REST |
| Versión de la API | 1.0.0 |
| Fecha | 1 de diciembre de 2026 |
| Especificación | OpenAPI 3 — [`api/openapi.json`](api/openapi.json) · [`api/openapi.yaml`](api/openapi.yaml) |
| Servicios documentados | 78 |

## Contenido

1. [Información general](#1-información-general)
2. [Autenticación y sesión](#2-autenticación-y-sesión)
3. [Formato de respuestas y errores](#3-formato-de-respuestas-y-errores)
4. [Referencia de servicios](#4-referencia-de-servicios)
5. [Modelos de datos de entrada](#5-modelos-de-datos-de-entrada)
6. [Ejemplos](#6-ejemplos)
7. [Mantenimiento de esta documentación](#7-mantenimiento-de-esta-documentación)

---

## 1. Información general

| Entorno | URL base |
|---|---|
| Producción | `https://concursos.cov.com.pe` |
| Desarrollo | `http://localhost:8080` |

- Todas las rutas empiezan con `/api`.
- El formato de intercambio es JSON (`application/json; charset=UTF-8`), salvo la subida de archivos (`multipart/form-data`) y las descargas (PDF, Excel o el archivo original).
- Fechas en formato ISO 8601 (`2026-12-31`, `2026-12-01T20:10:58`) y zona horaria de Lima (UTC−5).
- La especificación OpenAPI se puede abrir en https://editor.swagger.io para explorar la API de forma interactiva.

## 2. Autenticación y sesión

La API usa **sesión con cookie** y **protección CSRF**:

1. `POST /api/autenticacion/iniciar` con `{"correo": "...", "clave": "..."}` crea la sesión y devuelve la cookie `JSESSIONID`.
2. El servidor envía también la cookie `XSRF-TOKEN`. Toda petición `POST`, `PUT` o `DELETE` debe incluir su valor en la cabecera `X-XSRF-TOKEN`.
3. Las peticiones siguientes envían ambas cookies automáticamente desde el navegador.
4. `POST /api/autenticacion/salir` cierra la sesión.

**Autorización por rol**

| Zona | Rol requerido |
|---|---|
| Rutas públicas de `/api/autenticacion` | Ninguno |
| `/api/administracion/**` | `ADMIN` |
| `/api/concursos/**`, `/api/proyectos/**`, `/api/resultados/**`, `/api/panel/**` | `ADMIN` u `ORGANIZER` |
| `/api/jurado/**` | `JUDGE` |
| `/api/participante/**` | `PARTICIPANT` |
| Resto de `/api/**` | Cualquier usuario con sesión |

Además del rol, cada servicio verifica la **propiedad** del recurso: un organizador solo gestiona sus concursos, un jurado solo sus asignaciones y un participante solo sus proyectos.

**Límite de intentos:** el inicio de sesión, el registro y la recuperación de contraseña tienen un tope por IP y por cuenta. Al superarlo se responde `429`.

## 3. Formato de respuestas y errores

Los errores siempre devuelven un JSON con un mensaje legible para el usuario:

```json
{ "mensaje": "El correo o la contraseña no son correctos" }
```

| Código | Significado |
|---|---|
| 200 | Operación correcta |
| 400 | Datos inválidos o regla de negocio incumplida (por ejemplo, «La rúbrica ya no se puede cambiar») |
| 401 | Sin sesión, credenciales incorrectas o cuenta desactivada |
| 403 | Sin permiso para el recurso o correo aún no confirmado |
| 413 | Archivo mayor a 25 MB |
| 429 | Demasiados intentos; esperar antes de reintentar |
| 500 | Error inesperado (el detalle queda solo en los registros del servidor) |

## 4. Referencia de servicios

### 4.1 Autenticación

Ruta base: `/api/autenticacion` · Rol: Público o usuario con sesión

| Método | Ruta | Descripción | Entrada |
|---|---|---|---|
| `GET` | `/api/autenticacion/activacion` | Consulta los datos de una invitación de personal o participante antes de activarla. *(público)* | `token` |
| `POST` | `/api/autenticacion/activar` | Activa una cuenta invitada: crea la contraseña y registra la aceptación de privacidad. *(público)* | [`SolicitudActivacion`](#solicitudactivacion) |
| `GET` | `/api/autenticacion/configuracion` | Indica si el entorno muestra cuentas de prueba (solo en desarrollo). *(público)* | — |
| `POST` | `/api/autenticacion/confirmar-correo` | Confirma el correo con el token recibido por correo. *(público)* | [`SolicitudToken`](#solicitudtoken) |
| `POST` | `/api/autenticacion/iniciar` | Inicia sesión con correo y contraseña. Crea la sesión (cookie JSESSIONID). *(público)* | [`SolicitudInicio`](#solicitudinicio) |
| `GET` | `/api/autenticacion/invitacion/{codigo}` | Consulta un código de concurso: nombre, vigencia, dominio permitido y si exige apoderado. *(público)* | — |
| `POST` | `/api/autenticacion/olvide` | Envía un enlace para restablecer la contraseña (no revela si el correo existe). *(público)* | [`SolicitudOlvido`](#solicitudolvido) |
| `POST` | `/api/autenticacion/reenviar-confirmacion` | Envía un nuevo enlace de confirmación de correo. *(público)* | [`SolicitudOlvido`](#solicitudolvido) |
| `POST` | `/api/autenticacion/restablecer` | Define una nueva contraseña con un enlace de restablecimiento válido. *(público)* | [`SolicitudRestablecer`](#solicitudrestablecer) |
| `GET` | `/api/autenticacion/restablecer/validar` | Verifica si un enlace de restablecimiento sigue vigente. *(público)* | `token` |
| `POST` | `/api/autenticacion/salir` | Cierra la sesión actual. | — |
| `POST` | `/api/autenticacion/unirse` | Crea una cuenta de participante con el código de un concurso y envía el correo de confirmación. *(público)* | [`SolicitudUnirse`](#solicitudunirse) |
| `GET` | `/api/autenticacion/yo` | Devuelve el usuario con sesión activa y su rol. | — |

### 4.2 Administración

Ruta base: `/api/administracion` · Rol: Administrador

| Método | Ruta | Descripción | Entrada |
|---|---|---|---|
| `GET` | `/api/administracion/historial` | Historial de auditoría de toda la plataforma. | — |
| `GET` | `/api/administracion/instituciones` | Lista las instituciones registradas. | — |
| `POST` | `/api/administracion/instituciones` | Registra una institución. | [`SolicitudInstitucion`](#solicitudinstitucion) |
| `PUT` | `/api/administracion/instituciones/{id}` | Actualiza o desactiva una institución. | [`SolicitudInstitucion`](#solicitudinstitucion) |
| `GET` | `/api/administracion/usuarios` | Lista los usuarios con su rol, institución y estado. | — |
| `POST` | `/api/administracion/usuarios` | Crea un usuario con contraseña definida por el administrador (sin correo). | [`SolicitudUsuario`](#solicitudusuario) |
| `POST` | `/api/administracion/usuarios/importar` | Invita a varias personas desde un archivo Excel o CSV (multipart, campo «archivo»). | multipart: `archivo` |
| `POST` | `/api/administracion/usuarios/invitar` | Invita a un jurado, organizador o administrador por correo. | [`SolicitudInvitacionPersonal`](#solicitudinvitacionpersonal) |
| `GET` | `/api/administracion/usuarios/plantilla` | Descarga la plantilla de Excel para invitar personal. | — |
| `PUT` | `/api/administracion/usuarios/{id}` | Actualiza los datos, el rol o el estado de un usuario. | [`SolicitudUsuario`](#solicitudusuario) |
| `POST` | `/api/administracion/usuarios/{id}/reenviar-invitacion` | Reenvía la invitación a un usuario que aún no activó su cuenta. | — |

### 4.3 Concursos

Ruta base: `/api/concursos` · Rol: Administrador, organizador

| Método | Ruta | Descripción | Entrada |
|---|---|---|---|
| `GET` | `/api/concursos` | Lista los concursos visibles para el usuario. | — |
| `POST` | `/api/concursos` | Crea un concurso. | [`SolicitudConcurso`](#solicitudconcurso) |
| `GET` | `/api/concursos/{id}` | Detalle de un concurso con su lista de verificación y avance. | — |
| `PUT` | `/api/concursos/{id}` | Actualiza los datos de un concurso. | [`SolicitudConcurso`](#solicitudconcurso) |
| `DELETE` | `/api/concursos/{id}` | Elimina un concurso creado por error: solo en Borrador, sin inscritos ni proyectos, y enviando su nombre en «confirmacion». Borra también categorías, rúbrica, códigos y bases. | [`SolicitudEliminar`](#solicitudeliminar) |
| `GET` | `/api/concursos/{id}/asignaciones` | Proyectos, jurados disponibles y asignaciones actuales del concurso. | — |
| `PUT` | `/api/concursos/{id}/asignaciones` | Asigna y quita jurados en bloque; informa los conflictos de interés detectados. | [`SolicitudAsignaciones`](#solicitudasignaciones) |
| `GET` | `/api/concursos/{id}/bases` | Descarga el PDF de bases del concurso. | — |
| `POST` | `/api/concursos/{id}/bases` | Publica el PDF de bases del concurso (multipart, campo «archivo»). | multipart: `archivo` |
| `GET` | `/api/concursos/{id}/categorias` | Lista las categorías del concurso. | — |
| `POST` | `/api/concursos/{id}/categorias` | Crea una categoría. | [`SolicitudCategoria`](#solicitudcategoria) |
| `PUT` | `/api/concursos/{id}/categorias/{categoriaId}` | Actualiza o desactiva una categoría. | [`SolicitudCategoria`](#solicitudcategoria) |
| `PUT` | `/api/concursos/{id}/estado` | Cambia la fase del concurso respetando las reglas de transición. | [`SolicitudEstado`](#solicitudestado) |
| `GET` | `/api/concursos/{id}/evaluaciones` | Seguimiento de evaluaciones: estado de cada asignación y avance general. | — |
| `GET` | `/api/concursos/{id}/historial` | Historial de auditoría del concurso. | — |
| `PUT` | `/api/concursos/{id}/organizador` | Asigna otro organizador al concurso (administrador). | [`SolicitudOrganizador`](#solicitudorganizador) |
| `GET` | `/api/concursos/{id}/rubrica` | Devuelve la rúbrica, el peso total y si todavía es editable. | — |
| `POST` | `/api/concursos/{id}/rubrica` | Agrega un criterio a la rúbrica (solo antes de la evaluación). | [`SolicitudCriterio`](#solicitudcriterio) |
| `PUT` | `/api/concursos/{id}/rubrica/{criterioId}` | Modifica un criterio de la rúbrica (solo antes de la evaluación). | [`SolicitudCriterio`](#solicitudcriterio) |

### 4.4 Invitaciones de participantes

Ruta base: `/api/concursos/{id}/invitacion` · Rol: Administrador, organizador

| Método | Ruta | Descripción | Entrada |
|---|---|---|---|
| `GET` | `/api/concursos/{id}/invitacion` | Código de inscripción del concurso y lista de participantes inscritos. | — |
| `POST` | `/api/concursos/{id}/invitacion` | Genera (o cambia) el código de inscripción con sus condiciones. | [`SolicitudInvitacion`](#solicitudinvitacion) |
| `PUT` | `/api/concursos/{id}/invitacion/condiciones` | Edita vigencia, cupo, dominio y apoderado sin cambiar el código. | [`SolicitudInvitacion`](#solicitudinvitacion) |
| `PUT` | `/api/concursos/{id}/invitacion/desactivar` | Desactiva el código de inscripción. | — |
| `POST` | `/api/concursos/{id}/invitacion/participantes` | Inscribe a un participante por correo. | [`SolicitudParticipante`](#solicitudparticipante) |
| `POST` | `/api/concursos/{id}/invitacion/participantes/importar` | Inscribe participantes desde Excel o CSV (multipart, campo «archivo»). | multipart: `archivo` |
| `GET` | `/api/concursos/{id}/invitacion/participantes/plantilla` | Descarga la plantilla de Excel para inscribir participantes. | — |
| `POST` | `/api/concursos/{id}/invitacion/registrados/{usuarioId}/reenviar` | Reenvía la invitación a un participante inscrito. | — |
| `PUT` | `/api/concursos/{id}/invitacion/registrados/{usuarioId}/retirar` | Retira a un participante del concurso y, opcionalmente, su proyecto. | [`SolicitudRetiro`](#solicitudretiro) |

### 4.5 Proyectos

Ruta base: `/api/proyectos` · Rol: Administrador, organizador

| Método | Ruta | Descripción | Entrada |
|---|---|---|---|
| `GET` | `/api/proyectos` | Lista los proyectos, opcionalmente filtrados por concurso. | `concursoId` (opcional) |
| `POST` | `/api/proyectos` | Registra un proyecto (organizador). | [`SolicitudProyecto`](#solicitudproyecto) |
| `GET` | `/api/proyectos/{id}` | Detalle de un proyecto con sus evaluaciones. | — |
| `PUT` | `/api/proyectos/{id}` | Actualiza los datos de un proyecto. | [`SolicitudProyecto`](#solicitudproyecto) |
| `GET` | `/api/proyectos/{id}/archivo` | Descarga el archivo de un proyecto. | — |
| `PUT` | `/api/proyectos/{id}/observacion` | Registra la observación del organizador sobre un proyecto. | [`SolicitudObservacion`](#solicitudobservacion) |

### 4.6 Resultados

Ruta base: `/api/resultados` · Rol: Administrador, organizador

| Método | Ruta | Descripción | Entrada |
|---|---|---|---|
| `GET` | `/api/resultados/{id}` | Ranking del concurso con puestos, empates y puntaje por criterio. | — |
| `GET` | `/api/resultados/{id}/excel` | Exporta el ranking a Excel. | — |
| `GET` | `/api/resultados/{id}/pdf` | Exporta el ranking a PDF. | — |

### 4.7 Panel

Ruta base: `/api/panel` · Rol: Administrador, organizador

| Método | Ruta | Descripción | Entrada |
|---|---|---|---|
| `GET` | `/api/panel` | Indicadores del dashboard del administrador u organizador. | — |

### 4.8 Jurado

Ruta base: `/api/jurado` · Rol: Jurado

| Método | Ruta | Descripción | Entrada |
|---|---|---|---|
| `GET` | `/api/jurado/asignaciones` | Proyectos asignados al jurado con su estado. | — |
| `GET` | `/api/jurado/asignaciones/{id}` | Detalle de un proyecto asignado. | — |
| `GET` | `/api/jurado/asignaciones/{id}/archivo` | Descarga el archivo de un proyecto asignado. | — |
| `GET` | `/api/jurado/evaluaciones/{id}` | Rúbrica y puntajes guardados de una evaluación. | — |
| `PUT` | `/api/jurado/evaluaciones/{id}/borrador` | Guarda la evaluación como borrador. | [`SolicitudEvaluacion`](#solicitudevaluacion) |
| `POST` | `/api/jurado/evaluaciones/{id}/enviar` | Envía la evaluación de forma definitiva (no se puede modificar después). | [`SolicitudEvaluacion`](#solicitudevaluacion) |

### 4.9 Participante

Ruta base: `/api/participante` · Rol: Participante

| Método | Ruta | Descripción | Entrada |
|---|---|---|---|
| `POST` | `/api/participante/codigo` | Inscribe la cuenta actual en otro concurso con su código. | [`SolicitudCodigo`](#solicitudcodigo) |
| `GET` | `/api/participante/convocatorias/{id}/bases` | Descarga las bases de una convocatoria. | — |
| `GET` | `/api/participante/inicio` | Panel del participante: sus proyectos y convocatorias abiertas. | — |
| `GET` | `/api/participante/observaciones` | Observaciones del organizador sobre sus proyectos. | — |
| `GET` | `/api/participante/proyectos/{id}` | Seguimiento del proyecto: estado y línea de tiempo. | — |
| `GET` | `/api/participante/proyectos/{id}/archivo` | Descarga el archivo de su proyecto. | — |
| `POST` | `/api/participante/proyectos/{id}/archivo` | Reemplaza el archivo del proyecto (multipart, campo «archivo»). | multipart: `archivo` |
| `GET` | `/api/participante/registro` | Datos necesarios para registrar un proyecto (concursos y categorías). | `concursoId` (opcional) |
| `POST` | `/api/participante/registro` | Registra o actualiza el proyecto del participante con su archivo (multipart). | `concursoId`<br>`categoriaId` (opcional)<br>`titulo`<br>`resumen` (opcional)<br>`integrantes` (opcional)<br>`institucionGrado` (opcional)<br>multipart: `archivo` |
| `GET` | `/api/participante/resultados` | Resultados de los concursos en los que participa (cuando se cierran). | — |

## 5. Modelos de datos de entrada

Campos de los cuerpos JSON que reciben los servicios. Los nombres están en español, como en el código.

### SolicitudActivacion

| Campo | Tipo | Obligatorio |
|---|---|---|
| `aceptaPrivacidad` | boolean | No |
| `apoderado` | string | No |
| `autorizaApoderado` | boolean | No |
| `clave` | string | No |
| `confirmacion` | string | No |
| `token` | string | Sí |

### SolicitudAsignaciones

| Campo | Tipo | Obligatorio |
|---|---|---|
| `asignar` | array<string> | No |
| `quitar` | array<string> | No |

### SolicitudCategoria

| Campo | Tipo | Obligatorio |
|---|---|---|
| `activa` | boolean | No |
| `descripcion` | string | No |
| `nombre` | string | No |

### SolicitudCodigo

| Campo | Tipo | Obligatorio |
|---|---|---|
| `apoderado` | string | No |
| `autorizaApoderado` | boolean | No |
| `codigo` | string | No |

### SolicitudConcurso

| Campo | Tipo | Obligatorio |
|---|---|---|
| `condiciones` | string | No |
| `cupoMaximo` | integer (int32) | No |
| `descripcion` | string | No |
| `estado` | string: DRAFT, OPEN, EVALUATION, CLOSED | No |
| `fechaCierre` | string (date) | No |
| `fechaInicio` | string (date) | No |
| `minimoJurados` | integer (int32) | No |
| `nombre` | string | Sí |
| `tipo` | string | No |

### SolicitudCriterio

| Campo | Tipo | Obligatorio |
|---|---|---|
| `descripcion` | string | No |
| `nombre` | string | No |
| `peso` | number (double) | No |
| `puntajeMaximo` | number (double) | No |

### SolicitudEliminar

| Campo | Tipo | Obligatorio |
|---|---|---|
| `confirmacion` | string | No |

### SolicitudEstado

| Campo | Tipo | Obligatorio |
|---|---|---|
| `estado` | string: DRAFT, OPEN, EVALUATION, CLOSED | No |

### SolicitudEvaluacion

| Campo | Tipo | Obligatorio |
|---|---|---|
| `observaciones` | string | No |
| `puntajes` | object | No |

### SolicitudInicio

| Campo | Tipo | Obligatorio |
|---|---|---|
| `clave` | string | Sí |
| `correo` | string | Sí |

### SolicitudInstitucion

| Campo | Tipo | Obligatorio |
|---|---|---|
| `activa` | boolean | No |
| `ciudad` | string | No |
| `nombre` | string | No |

### SolicitudInvitacion

| Campo | Tipo | Obligatorio |
|---|---|---|
| `dominio` | string | No |
| `maximoUsos` | integer (int32) | No |
| `requiereApoderado` | boolean | No |
| `venceEn` | string (date) | No |

### SolicitudInvitacionPersonal

| Campo | Tipo | Obligatorio |
|---|---|---|
| `correo` | string | No |
| `institucionId` | integer (int64) | No |
| `nombre` | string | No |
| `rol` | string: ADMIN, ORGANIZER, JUDGE, PARTICIPANT | No |

### SolicitudObservacion

| Campo | Tipo | Obligatorio |
|---|---|---|
| `observacion` | string | No |

### SolicitudOlvido

| Campo | Tipo | Obligatorio |
|---|---|---|
| `correo` | string | Sí |

### SolicitudOrganizador

| Campo | Tipo | Obligatorio |
|---|---|---|
| `organizadorId` | integer (int64) | No |

### SolicitudParticipante

| Campo | Tipo | Obligatorio |
|---|---|---|
| `correo` | string | No |
| `nombre` | string | No |

### SolicitudProyecto

| Campo | Tipo | Obligatorio |
|---|---|---|
| `categoriaId` | integer (int64) | No |
| `concursoId` | integer (int64) | No |
| `institucionGrado` | string | No |
| `integrantes` | array<string> | No |
| `resumen` | string | No |
| `titulo` | string | No |

### SolicitudRestablecer

| Campo | Tipo | Obligatorio |
|---|---|---|
| `clave` | string | No |
| `confirmacion` | string | No |
| `token` | string | Sí |

### SolicitudRetiro

| Campo | Tipo | Obligatorio |
|---|---|---|
| `retirarProyecto` | boolean | No |

### SolicitudToken

| Campo | Tipo | Obligatorio |
|---|---|---|
| `token` | string | Sí |

### SolicitudUnirse

| Campo | Tipo | Obligatorio |
|---|---|---|
| `aceptaPrivacidad` | boolean | No |
| `apoderado` | string | No |
| `autorizaApoderado` | boolean | No |
| `clave` | string | No |
| `codigo` | string | Sí |
| `confirmacion` | string | No |
| `correo` | string | No |
| `nombre` | string | No |

### SolicitudUsuario

| Campo | Tipo | Obligatorio |
|---|---|---|
| `activo` | boolean | No |
| `clave` | string | No |
| `correo` | string | No |
| `institucionId` | integer (int64) | No |
| `nombre` | string | No |
| `rol` | string: ADMIN, ORGANIZER, JUDGE, PARTICIPANT | No |

## 6. Ejemplos

**Iniciar sesión (cURL)**

```bash
# 1) Obtener la cookie CSRF
curl -c cookies.txt https://concursos.cov.com.pe/api/autenticacion/configuracion

# 2) Iniciar sesión enviando el token en la cabecera
TOKEN=$(grep XSRF-TOKEN cookies.txt | awk '{print $7}')
curl -b cookies.txt -c cookies.txt -H "Content-Type: application/json" -H "X-XSRF-TOKEN: $TOKEN" \
     -d '{"correo":"organizador@dominio.pe","clave":"********"}' \
     https://concursos.cov.com.pe/api/autenticacion/iniciar
```

**Crear un criterio de rúbrica**

```http
POST /api/concursos/1/rubrica
Content-Type: application/json
X-XSRF-TOKEN: <token>

{ "nombre": "Metodología", "descripcion": "Rigor del procedimiento", "puntajeMaximo": 20, "peso": 25 }
```

**Enviar una evaluación**

```http
POST /api/jurado/evaluaciones/7/enviar
Content-Type: application/json
X-XSRF-TOKEN: <token>

{ "puntajes": { "1": 18, "2": 16, "3": 17, "4": 19 }, "observaciones": "Buen trabajo de campo." }
```

**Respuesta de error**

```http
HTTP/1.1 400 Bad Request
Content-Type: application/json

{ "mensaje": "Solo se puede calificar mientras el concurso está «En evaluación» (ahora está «Cerrado»)" }
```

## 7. Mantenimiento de esta documentación

- `api/openapi.json` y `api/openapi.yaml` se regeneran automáticamente al ejecutar `./mvnw test` (prueba `GeneradorOpenApiTest`), a partir de los controladores reales.
- Si cambia un servicio, revisar el diff de `openapi.json` en el commit y actualizar la descripción correspondiente en este documento.
- La herramienta de generación (springdoc-openapi) solo se usa en las pruebas: la aplicación publicada no expone `/v3/api-docs`.
