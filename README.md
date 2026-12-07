# AuthCore Service

Servicio de autenticación y autorización de Ferretería Ambiente Murano 3D. Registra usuarios,
valida credenciales con BCrypt y emite el JWT que consume el servicio de dominio. El dominio valida
ese token con la misma clave compartida, sin llamar a AuthCore en cada petición.

- Spring Boot 4.1.1 · Java 21 · Gradle 9.7.1 (wrapper)
- MySQL 8.4 · Spring Data JPA · Hibernate (`ddl-auto: update`)
- Spring Security stateless · BCrypt · JJWT 0.12.6
- Puerto 8081 · arquitectura hexagonal

## Requisitos

- Java 21
- MySQL 8.4 (o Docker para levantar todo)
- Gradle no es necesario: el wrapper viene en el repositorio

## Arranque

Con Docker (MySQL y el servicio):

```bash
cd authcore
docker compose up -d --build
```

En local, con MySQL escuchando en `localhost:3306`:

```bash
cd authcore
bash gradlew bootRun
```

El wrapper está sin bit de ejecución en el repositorio. Usa `bash gradlew`, o ejecuta una sola vez
`chmod +x gradlew` para poder usar `./gradlew`.

La base `authcore_db` debe existir antes de arrancar. Con el `docker compose` de este repo se crea
automáticamente; la URL por defecto apunta a `jdbc:mysql://localhost:3306/authcore_db`.

## Demo completa (con `domain`)

El sistema completo (AuthCore + API de dominio + frontend) se levanta desde el repo hermano `domain`.
Los dos repositorios deben quedar en la misma carpeta: `pi/domain` y `pi/authcore`.

```bash
cd ../domain   # desde la raíz de authcore/
./scripts/generar-env.sh
docker compose -f docker-compose.yml -f docker-compose.dev.yml build
docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d
./scripts/seed.sh
# http://localhost:8080 → admin / admin123
```

El `docker compose up -d --build` de **este** repo sirve solo para trabajar en AuthCore aislado
(MySQL y servicio en 8081). La guía paso a paso, con los datos de demo y los problemas comunes, está
en `../domain/docs-tecnicos/puesta-en-marcha-demo.md`.

## Configuración

Variables de entorno (los valores por defecto están en `src/main/resources/application.yml`):

| Variable | Para qué | Valor por defecto |
|---|---|---|
| `SPRING_DATASOURCE_URL` | URL JDBC de MySQL | `jdbc:mysql://localhost:3306/authcore_db?...` |
| `SPRING_DATASOURCE_USERNAME` | Usuario de la base | `root` |
| `SPRING_DATASOURCE_PASSWORD` | Contraseña de la base | `1312` |
| `JWT_SECRET` | Clave compartida para firmar y validar el JWT | valor de ejemplo |
| `AUTHCORE_SEED_ENABLED` | Crea el seed de desarrollo solo si la base no tiene usuarios (`true`/`false`) | `true` |
| `CLOUDINARY_URL` | Credencial firmada de Cloudinary (`cloudinary://key:secret@cloud`) para las imágenes de usuario | vacío |
| `CLOUDINARY_CLOUD_NAME` | Alternativa sin secret: nombre de la nube | vacío |
| `CLOUDINARY_UPLOAD_PRESET` | Alternativa sin secret: preset unsigned con permiso de subida | vacío |
| `MAIL_HOST` | Servidor SMTP para el enlace de verificación (p. ej. `smtp.gmail.com`) | vacío |
| `MAIL_PORT` | Puerto SMTP | `587` |
| `MAIL_USERNAME` | Cuenta SMTP | vacío |
| `MAIL_PASSWORD` | Contraseña de aplicación del buzón | vacío |
| `MAIL_FROM` | Remitente del correo | `MAIL_USERNAME` o `no-reply@localhost` |
| `MAIL_VERIFICATION_URL` | URL pública de la pantalla `/verificar-correo`; el servicio añade `?token=` | `http://localhost:8080/verificar-correo` |
| `ADMIN_EMAIL` | Correo verificado del administrador; recibe el código de 6 dígitos para promover a otro usuario | vacío |

Sin `ADMIN_EMAIL` (o si el SMTP no está configurado) la promoción a `ADMIN` queda bloqueada: el
código no se puede enviar y el modal lo explica. El correo del admin se marca como verificado al
arrancar; si el admin ya existía sin correo, se rellena en ese momento.

`JWT_SECRET` debe ser largo y aleatorio (mínimo 32 bytes UTF-8) y coincidir exactamente con el que
usa el servicio de dominio. No lo commitees ni lo escribas en `application.yml`.

`docker compose` usa su propia base (`authcoredb`) y credenciales (`authcore` / `authcore`); no
comparte los valores por defecto del arranque local.

## API

Base: `/api/auth`. Contrato completo en `domain/docs-tecnicos/api/authcore-openapi.yaml`.

| Método | Ruta | Acceso | Cuerpo | Respuesta |
|---|---|---|---|---|
| POST | `/register` | Público | `{"username","password","email","imageUrl"?}` | `201 {"id","username","imageUrl","emailVerificationRequired"}`; `400` si falta el correo |
| POST | `/login` | Público | `{"username","password"}` | `200 {"token"}`; `403` si el correo no está verificado |
| GET | `/verify-email?token=` | Público | — | `200 {"mensaje"}`; `400` si el enlace no es válido o venció |
| POST | `/resend-verification` | Público | `{"username"}` | `202` siempre (no revela si la cuenta existe) |
| POST | `/users` | ADMIN | `{"username","password","email"?,"imageUrl"?}` | `201 {"id","username","imageUrl","emailVerificationRequired"}`; `409` usuario o correo repetido |
| POST | `/users/{id}/role-challenge` | ADMIN | `{"password"}` | `202 {"emailEnmascarado","expiresInMinutes"}`; `401` contraseña incorrecta, `409` sin correo, `429` espera, `503` sin SMTP |
| POST | `/users/{id}/roles` | ADMIN | `{"role":"ADMIN"\|"USER","code":"123456"}` | `204`; `400` código inválido o vencido, `429` intentos agotados |
| GET | `/users` | ADMIN | — | `200 {"total","pagina","tamano","totalPaginas","usuarios":[{"id","username","roles","imageUrl"}]}` |
| GET | `/me` | Autenticado | — | `200 {"id","username","roles","imageUrl","email","emailVerified"}` |
| POST | `/me/image` | Autenticado | `multipart/form-data: archivo` | `200 {"imageUrl"}` |

`imageUrl` es opcional: si el cliente no sube nada se guarda `null` y el front puede mostrar la
inicial del usuario. Cuando se envía, debe ser una URL `http(s)` de máximo 512 caracteres
(normalmente una URL de Cloudinary).

`email` es obligatorio en el registro público (`POST /register`): sin un correo válido la API
responde `400` y no crea la cuenta. Al registrarse, la cuenta queda sin verificar: se envía un
enlace de un solo uso (24 horas) y el login responde 403 hasta consumirlo. El enlace apunta a
`MAIL_VERIFICATION_URL` con `?token=`. Solo se guarda el hash SHA-256 del token. Las cuentas sin
correo creadas por otros medios (admin, seed) inician sesión como antes. Si el SMTP falla, el
registro se completa igual y el usuario puede pedir el reenvío.

El alta desde el panel (`POST /users`) es solo para ADMIN y permite correo opcional: sin correo la
cuenta queda verificada y puede iniciar sesión de inmediato; con correo se envía el enlace y el login
queda bloqueado hasta consumirlo. El rol asignado siempre es USER.

Los correos de verificación y de código de rol se envían en HTML con el logo incrustado (CID, sin
depender de una URL pública) y conservan una alternativa de texto plano. Las plantillas viven en
`src/main/resources/email/verification.html` y `src/main/resources/email/role-change.html`, el logo
en `src/main/resources/email/logo-murano.png` y el remitente visible es `Ferretería Ambiente Murano`.

La foto de perfil se sube con `POST /me/image` (multipart, campo `archivo`): JPG, PNG o WebP de
máximo 2 MB. El backend la publica en Cloudinary y guarda la URL; el navegador nunca recibe el API
secret.

Cloudinary admite dos modos: **firmado** con `CLOUDINARY_URL` (recomendado) o **unsigned** con
`CLOUDINARY_CLOUD_NAME` + `CLOUDINARY_UPLOAD_PRESET`, útil cuando la API key no tiene permiso de
subida. Sin ninguno de los dos el servicio arranca igual y esa ruta responde 503.

Las rutas protegidas esperan `Authorization: Bearer <token>`.

Errores: JSON `{"error": "..."}`.

| Situación | Estado |
|---|---|
| Usuario ya registrado | 409 |
| Credenciales inválidas | 401 |
| Usuario no encontrado | 404 |
| Validación de campos | 400 |
| Sin token, token inválido o rol insuficiente | 403 |

`POST /users/{id}/role-challenge` exige la contraseña del admin autenticado y envía un código de 6
dígitos a su `ADMIN_EMAIL` (10 minutos, 5 intentos, un solo uso). `POST /users/{id}/roles` exige ese
código; sin él responde 400 y no modifica roles. Solo agrega el rol: no existe operación para
quitarlo.

## Token JWT

El token se firma con HMAC usando los bytes UTF-8 de `JWT_SECRET`. Con un secreto de 48 a 63 bytes el
algoritmo es HS384. Claims:

- `sub`: nombre de usuario
- `uid`: id del usuario
- `roles`: lista de roles (`ADMIN`, `USER`)
- `iat` y `exp`: emisión y expiración (1 hora por defecto, `authcore.jwt.expiration-ms`)

El servicio de dominio debe validar la firma con la misma clave y mapear cada rol a una authority
`ROLE_<rol>`.

## Usuario admin inicial y seed de desarrollo

`DataSeedRunner` corre antes de `AdminBootstrapRunner` y, **solo si no existe ningún usuario**,
crea 12 cuentas de ejemplo (incluido `admin`) con contraseña hasheada con BCrypt y la URL de un
retrato real alojado en Cloudinary. Si la tabla ya tiene usuarios, no crea cuentas nuevas, pero
repara las fotos de los usuarios demo que estén vacías o apunten a un cloud obsoleto, sin tocar
las fotos válidas que se hayan subido después.

| Usuario | Contraseña | Roles | Correo |
|---|---|---|---|
| `admin` | `admin123` | `ADMIN`, `USER` | `ADMIN_EMAIL` (lo asigna `AdminBootstrapRunner`) |
| `heyley` | `Demo1234` | `ADMIN`, `USER` | `heyleyparada14@gmail.com`, verificado |
| `juandavid` | `Demo1234` | `ADMIN`, `USER` | `juandavidbp2006@gmail.com`, verificado |
| `maria.gomez`, `juan.perez`, `ana.rodriguez`, `carlos.mendoza`, `lucia.fernandez`, `diego.ramirez`, `sofia.torres`, `miguel.vargas`, `valentina.rojas` | `Demo1234` | `USER` | — |

Los admins del seed se crean con el correo ya verificado, así pueden iniciar sesión sin consumir un
enlace de verificación.

Como el seed ya incluye `admin`, `AdminBootstrapRunner` lo detecta y no lo duplica. Para desactivar
el seed en cualquier entorno usa `AUTHCORE_SEED_ENABLED=false`; `AdminBootstrapRunner` seguirá
creando el admin si falta. Cambia las contraseñas por defecto en cuanto el servicio quede expuesto
o compartido.

## Pruebas

```bash
cd authcore
bash gradlew test
```

La prueba actual (`AuthcoreServiceApplicationTests`) es un `@SpringBootTest`: levanta el contexto
completo y necesita MySQL accesible en la URL configurada.

## Estructura

```
src/main/java/com/pamplona/authcore/
├── domain/                 # User, Role: sin Spring ni JPA
├── application/
│   ├── ports/in|out/       # casos de uso (entrada) y contratos (salida)
│   ├── service/            # AuthService: implementa los casos de uso
│   └── exception/          # excepciones de aplicación
└── infrastructure/
    ├── adapters/in/rest/   # AuthController, DTOs y manejo global de errores
    ├── adapters/out/       # JPA (usuarios) y seguridad (BCrypt, JWT)
    └── config/             # SecurityConfig, filtro JWT, seed y bootstrap del admin
```

## Docker

`docker compose up -d --build` levanta:

- `authcore-db`: MySQL 8.4, base `authcoredb`, volumen persistente
- `authcore-service`: este servicio, publicado en el puerto 8081

## Diferencias conocidas

Documentadas en la especificación OpenAPI (decisión D2):

- La contraseña exige mínimo 8 caracteres, con al menos una letra y un número (HU-1).
- El nombre de usuario exige entre 3 y 50 caracteres y no admite espacios.
- El registro y el login están limitados por IP y responden 429 al superar el límite.
- Las rutas protegidas responden 403, no 401, cuando falta el token o es inválido.
- El usuario `admin` se crea con una contraseña fija definida en `AdminBootstrapRunner`.
