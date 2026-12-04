# Evalúa Concursos

Plataforma web para gestionar y evaluar concursos académicos, ferias científicas y convocatorias de innovación de principio a fin: convocatoria, inscripción con código, asignación de jurados, evaluación con rúbrica digital y ranking automático.

| | |
|---|---|
| **Producción** | https://concursos.cov.com.pe |
| **Demostración sin servidor** | https://edgarvilca.github.io/plataforma-concursos/ |
| **Versión** | 1.0.0 |
| **Estado** | En producción |

## Contenido

- [Características](#características)
- [Roles](#roles)
- [Tecnologías](#tecnologías)
- [Inicio rápido](#inicio-rápido)
- [Scripts disponibles](#scripts-disponibles)
- [Estructura del proyecto](#estructura-del-proyecto)
- [Pruebas](#pruebas)
- [Despliegue](#despliegue)
- [Documentación](#documentación)
- [Autores](#autores)

## Características

- **Ciclo completo del concurso** con fases controladas: Borrador → Inscripciones abiertas → En evaluación → Cerrado.
- **Inscripción con código o QR** por concurso, con vigencia, cupo, dominio de correo permitido y autorización del apoderado para menores.
- **Invitaciones masivas** de jurados, organizadores y participantes por correo o con listas de Excel.
- **Rúbricas ponderadas** con validación del 100 % y bloqueo durante la evaluación.
- **Asignación de jurados** con mínimo por proyecto y detección de conflictos de interés por institución.
- **Evaluación digital** con borradores y envío definitivo.
- **Ranking automático** con desempate por criterio de mayor peso y exportación a Excel y PDF.
- **Historial de auditoría** de todas las acciones importantes.
- **Seguridad:** BCrypt, sesión con CSRF, límite de intentos, enlaces de un solo uso y validación de archivos por contenido.
- **Diseño adaptable** a computadoras y celulares.

## Roles

| Rol | Funciones principales |
|---|---|
| Administrador | Usuarios, instituciones, configuración e historial de la plataforma |
| Organizador | Concursos, categorías, rúbrica, inscripción de participantes, jurados y resultados |
| Jurado | Evaluación de los proyectos asignados |
| Participante | Inscripción, registro de proyecto, seguimiento y resultados |

## Tecnologías

| Capa | Tecnologías |
|---|---|
| Frontend | React 19, Vite 8, React Router 7, Bootstrap 5.3 |
| Backend | Java 21, Spring Boot 3.3 (Web, Security, Data JPA, Validation, Actuator) |
| Base de datos | PostgreSQL (Neon) en producción con Flyway · H2 o MySQL/MariaDB en desarrollo |
| Archivos | Cloudflare R2 (producción) · carpeta local (desarrollo) |
| Correo | API de Brevo |
| Reportes | Apache POI (Excel) · OpenPDF (PDF) |
| Infraestructura | Docker, Render, Cloudflare DNS, GitHub Actions, Dependabot |

## Inicio rápido

**Requisitos:** JDK 21, Node.js 20 o superior y Git.

```bash
git clone https://github.com/EDGARvilca/plataforma-concursos.git
cd plataforma-concursos

# 1. Compilar el frontend
cd frontend
npm install
npm run build
cd ..

# 2. Iniciar el servidor (H2 y datos de ejemplo)
./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run
```

Abrir http://localhost:8080. Cuentas de prueba (solo en desarrollo y en la demostración):

| Rol | Correo | Contraseña |
|---|---|---|
| Administrador | admin@demo.pe | Admin123* |
| Organizador | organizador@demo.pe | Org123* |
| Jurado | jurado@demo.pe | Jurado123* |
| Participante | participante@demo.pe | Part123* |

En producción no existen cuentas de prueba: el primer administrador se crea con variables de entorno.

## Scripts disponibles

| Comando | Ubicación | Descripción |
|---|---|---|
| `./mvnw spring-boot:run` | raíz | Inicia el backend en el puerto 8080 |
| `./mvnw spring-boot:run -Dspring-boot.run.profiles=mysql` | raíz | Inicia con MySQL/MariaDB (`evalua_concursos`) |
| `./mvnw test` | raíz | Pruebas del backend y regeneración del contrato OpenAPI |
| `npm run dev` | `frontend/` | Interfaz con recarga automática en el puerto 5173 |
| `npm run build` | `frontend/` | Compila el frontend para el servidor |
| `npm run build:web` | `frontend/` | Compila la demostración sin servidor en `docs/` (GitHub Pages) |
| `npm test` | `frontend/` | Pruebas del frontend |

## Estructura del proyecto

```text
├── src/main/java/com/concursos/plataforma/
│   ├── api/          Controladores REST
│   ├── config/       Seguridad y arranque
│   ├── model/        Entidades JPA
│   ├── repository/   Acceso a datos
│   └── service/      Reglas de negocio, almacenamiento y correo
├── src/main/resources/
│   ├── application*.properties   Perfiles: desarrollo, mysql y prod
│   └── db/migration/             Migraciones Flyway
├── frontend/src/     Aplicación React (páginas por rol, componentes y servicios)
├── documentacion/    Manuales y contrato de la API
├── docs/             Demostración publicada en GitHub Pages (generada)
├── Dockerfile        Imagen de producción
└── render.yaml       Servicio en Render
```

## Pruebas

| Conjunto | Herramienta | Pruebas |
|---|---|---|
| Backend | JUnit 5, Spring Boot Test | 74 |
| Frontend | Vitest | 13 |

GitHub Actions ejecuta todas las pruebas en cada `push` a `main` y en cada *pull request*.

## Despliegue

Cada `push` a la rama `main` se despliega automáticamente en Render usando el `Dockerfile`. La guía completa (Neon, Cloudflare R2, Brevo, Render y dominio) está en el [manual de instalación y despliegue](documentacion/MANUAL_INSTALACION.md).

## Documentación

| Documento | Dirigido a |
|---|---|
| [Manual de usuario](documentacion/MANUAL_USUARIO.md) | Administradores, organizadores, jurados y participantes |
| [Manual técnico](documentacion/MANUAL_TECNICO.md) | Desarrolladores que mantienen o amplían el código |
| [Documentación de la API](documentacion/API.md) | Desarrolladores e integradores ([OpenAPI](documentacion/api/openapi.yaml)) |
| [Manual de instalación y despliegue](documentacion/MANUAL_INSTALACION.md) | Responsables de infraestructura |

## Autores

Proyecto desarrollado por estudiantes de Ingeniería de Sistemas e Informática de la Universidad Tecnológica del Perú:

- Gonzales Chancayauri, Jose David
- Gutierrez Leon, Jean Pierre
- Vilcapoma Orihuela, Edgar Luis

Responsable: Evalúa Concursos — RUC 10746979156.
