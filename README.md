# Evalúa Concursos

Es una página web para organizar concursos de principio a fin: armas la convocatoria, defines las categorías y la rúbrica, los participantes se inscriben solos con un código, le asignas jurados a cada proyecto, ellos califican y al final sale el ranking solito.

## Pruébala aquí

👉 **https://edgarvilca.github.io/plataforma-concursos/**

Funciona en compu y en celular, no tienes que instalar nada. Entra con cualquiera de las cuentas de prueba que están más abajo (en el login hay botones que te las llenan solas).

Ojo con algo: esa versión **no tiene servidor**. Lo que registres se guarda en tu propio navegador, así que no se pierde si recargas, pero otra persona no va a ver tus cambios. Si quieres empezar de cero, entra como administrador y en **Configuración** está el botón para volver a los datos de ejemplo. Para probar el registro con código usa `OLIM-2026`.

## ¿Quién hace qué?

- **Administrador:** invita a jurados y organizadores (uno por uno o desde Excel), maneja las instituciones y la configuración, y ve el historial de toda la plataforma.
- **Organizador:** crea los concursos, sus categorías y rúbrica, comparte el código de invitación (o su QR), asigna jurados y ve los resultados.
- **Jurado:** ve solo los proyectos que le tocaron y los califica con la rúbrica. Puede guardar borrador y, cuando está seguro, lo envía.
- **Participante:** se registra con el código del concurso (o lo invita el organizador), inscribe su proyecto, ve en qué etapa va y lee las observaciones.

### Cuentas de prueba

| Rol | Correo | Contraseña |
|-----|--------|------------|
| Administrador | admin@demo.pe | Admin123* |
| Organizador | organizador@demo.pe | Org123* |
| Jurado | jurado@demo.pe | Jurado123* |
| Participante | participante@demo.pe | Part123* |

Son solo para probar. En producción no existen: ahí el primer administrador se crea con variables de entorno (ver [DESPLIEGUE.md](DESPLIEGUE.md)).

## Las reglas que respeta

**Fases del concurso.** Solo se avanza en este orden: Borrador → Inscripciones abiertas → En evaluación → Cerrado. Un concurso cerrado solo lo puede reabrir un administrador, y queda registrado.

- Para pasar a «En evaluación»: la rúbrica tiene que sumar 100 %, tiene que haber proyectos y cada uno con su mínimo de jurados.
- La rúbrica solo se puede editar antes de evaluar. Cambiarla con notas puestas movería el ranking por detrás.
- Los jurados solo califican mientras el concurso está «En evaluación». Una evaluación enviada ya no se puede cambiar, ni desde la pantalla ni llamando a la API directamente.
- No se asigna un jurado de la misma institución que el participante o el proyecto (conflicto de interés). El sistema avisa cuál no asignó.

**Puntaje y ranking.** El puntaje de cada jurado es `Σ((puntaje / máximo) × peso) / Σ pesos × 100`, y el ranking usa el promedio de los jurados que ya enviaron. Si dos proyectos empatan, gana el que tiene mejor promedio en el criterio de mayor peso, luego en el siguiente, y así. Si aun así son iguales, **comparten el puesto** (1º, 2º, 2º, 4º). Nunca se decide al azar.

**Inscripción con código.** Cada concurso tiene un código (con enlace y QR) que solo crea cuentas de participante. El organizador le pone fecha de vencimiento, tope de inscritos, dominio de correo permitido y, si son menores de edad, pide la autorización del apoderado. Quien se registra confirma su correo; si no lo hace en 48 horas, su cuenta se borra sola y libera el cupo. El organizador también puede **inscribir él mismo** a los participantes, uno por uno o con una lista de Excel (por ejemplo, todo un salón): a quien no tiene cuenta le llega un enlace para crear su contraseña y a quien ya tiene, un aviso; estos no ocupan cupos del código. El organizador puede editar las condiciones sin cambiar el código (los afiches impresos siguen sirviendo) y retirar a quien se coló.

**Jurados y organizadores.** No se registran solos: el administrador los invita escribiendo su nombre, correo y rol, o subiendo una lista en Excel o CSV (hay una plantilla para descargar). A cada persona le llega un correo con un enlace (dura 7 días y sirve una vez) y ella misma crea su contraseña, así el administrador nunca la conoce. Las filas del Excel con problemas (rol mal escrito, correo repetido, institución que no existe) se informan con su número de fila, sin frenar al resto. Si se pierde el correo, el administrador lo reenvía con un clic.

**Historial.** Cada cambio importante (fases, rúbrica, jurados, notas enviadas, invitaciones, usuarios) queda registrado con quién lo hizo y cuándo. Sirve para responder un reclamo.

## Seguridad

- Contraseñas cifradas con BCrypt, sesión con cookie y protección CSRF.
- Tope de intentos en el login, el registro y la recuperación de contraseña.
- Los enlaces de los correos vencen, sirven una sola vez y en la base solo se guarda su huella (hash).
- Los archivos subidos se revisan por dentro: un `.pdf` tiene que ser de verdad un PDF, no basta con el nombre.
- En producción no hay cuentas demo, la consola de la base está apagada y la cookie solo viaja por HTTPS.

## Con qué está hecha

| Parte | Herramientas |
|-------|--------------|
| Lo que se ve (frontend) | React, Vite, React Router, Bootstrap y estilos propios |
| El servidor (backend) | Spring Boot con Java 21 y Spring Security |
| Base de datos | H2 o MySQL en desarrollo; PostgreSQL (Neon) en producción, con migraciones de Flyway |
| Archivos | Carpeta local en desarrollo; Cloudflare R2 en producción |
| Correo | Zoho Mail (en desarrollo los correos salen en la consola) |
| Reportes | Excel (Apache POI) y PDF (OpenPDF) |

La traté de hacer liviana para que cargue bien hasta en celulares sencillos: cada pantalla se descarga recién cuando la abres, le saqué a Bootstrap todo lo que no se usaba, las listas largas se muestran de a 50 y en pantallas chicas las tablas se ven como tarjetas.

## Si quieres correrla en tu compu

Necesitas Java 21 y Node 20 o más.

```bash
cd frontend
npm install
npm run build
cd ..
./mvnw spring-boot:run
```

Y entras a http://localhost:8080. Así usa H2, una base que vive en la carpeta `data/`. Si prefieres MySQL (por ejemplo, el de XAMPP), crea la base `evalua_concursos` y arranca con:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=mysql
```

Si solo vas a mover cosas del diseño, deja el servidor corriendo y en otra terminal haz `npm run dev` dentro de `frontend/`. Se abre en http://localhost:5173 y se actualiza solo cada vez que guardas.

### Pruebas

```bash
./mvnw test             # servidor: reglas, seguridad por rol, migraciones
cd frontend && npm test # frontend: reglas de la versión sin servidor
```

GitHub las corre solas en cada push (ver `.github/workflows/pruebas.yml`) y Dependabot avisa cuando una librería necesita actualizarse por seguridad.

### Para actualizar la página publicada

```bash
cd frontend
npm run build:web
```

Eso deja todo en la carpeta `docs/`, que es la que publica GitHub Pages. Luego haces commit y push, y en un par de minutos ya está.

### Para ponerla en internet de verdad

Está todo en [DESPLIEGUE.md](DESPLIEGUE.md): Render con Docker, base en Neon, archivos en R2, correo con Zoho y el dominio en Cloudflare.

## Cómo está ordenado el código

```
frontend/src/
  paginas/        las pantallas, separadas por rol
  componentes/    piezas que se repiten (menú, gráficos, podio, QR, historial)
  servicios/      la conexión con el servidor (o con los datos del navegador)
  contexto/       quién inició sesión
  utilidades/     formato de fechas, estados y preferencias
src/main/java/com/concursos/plataforma/
  api/            lo que recibe y responde el servidor
  service/        las reglas del negocio (fases, ranking, invitaciones, historial)
  service/almacen dónde se guardan los archivos (carpeta local o R2)
  repository/     acceso a la base de datos
  model/          las tablas
  config/         seguridad, datos de ejemplo y administrador inicial
src/main/resources/db/migration/   migraciones de la base para producción
```
