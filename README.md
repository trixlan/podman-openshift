# Productos API — Quarkus + Podman + OpenShift

API REST de ejemplo para gestionar un catálogo de productos. Desarrollada con **Quarkus 3.8** y **PostgreSQL**. Diseñada para correr localmente con **Podman** y desplegarse en **OpenShift** desde el CLI.

## Stack

- Java 17
- Quarkus 3.8.6 (fast-jar)
- PostgreSQL 15
- Podman / podman-compose (local)
- OpenShift 4.x + `oc` CLI (producción)

## Endpoints disponibles

| Método | URL | Descripción |
|--------|-----|-------------|
| GET | `/productos` | Listar todos |
| GET | `/productos/{id}` | Obtener por ID |
| GET | `/productos/count` | Contar registros |
| POST | `/productos` | Crear producto |
| PUT | `/productos/{id}` | Actualizar producto |
| DELETE | `/productos/{id}` | Eliminar producto |
| GET | `/health` | Estado general |
| GET | `/health/ready` | Readiness probe |
| GET | `/health/live` | Liveness probe |

---

## PARTE 1 — Ejecutar en local con Podman

### Prerrequisitos

- Java 17+ (`java -version`)
- Maven 3.9+ (`mvn -version`)
- Podman 4+ (`podman version`)
- podman-compose (`pip install podman-compose` o `dnf install podman-compose`)

### Paso 1 — Compilar la aplicación

```bash
mvn package -DskipTests
```

Esto genera el artefacto en `target/quarkus-app/`.

### Paso 2 — Construir la imagen de contenedor

```bash
podman build -f src/main/docker/Dockerfile.jvm -t localhost/productos-api:latest .
```

Verifica que la imagen existe:

```bash
podman images | grep productos-api
```

### Paso 3 — Levantar con podman-compose

El archivo `docker-compose.yml` orquesta la app y PostgreSQL:

```bash
podman-compose up -d
```

Verifica que los contenedores están corriendo:

```bash
podman ps
```

Debes ver `productos-postgres` y `productos-app` en estado `Up`.

### Paso 4 — Probar la API

Abre el navegador en **http://localhost:8080** para ver la documentación de endpoints.

O usa `curl`:

```bash
# Crear un producto
curl -X POST http://localhost:8080/productos \
  -H "Content-Type: application/json" \
  -d '{"nombre":"Laptop","descripcion":"Laptop de alto rendimiento","precio":15000.00,"stock":10}'

# Listar productos
curl http://localhost:8080/productos

# Health check
curl http://localhost:8080/health
```

### Paso 5 — Detener los contenedores

```bash
podman-compose down
```

Para eliminar también los volúmenes (borra los datos de PostgreSQL):

```bash
podman-compose down -v
```

### Ejecutar pruebas unitarias

Las pruebas usan H2 en memoria, no necesitas Docker ni Podman:

```bash
mvn test
```

### Modo desarrollo (live reload)

Para desarrollo local sin contenedores, ejecuta en modo dev. Quarkus levanta PostgreSQL automáticamente con Dev Services si tienes Podman activo:

```bash
mvn quarkus:dev
```

---

## PARTE 2 — Desplegar en OpenShift

### Prerrequisitos

- `oc` CLI instalado y configurado
- Acceso a un clúster OpenShift 4.x
- Cuenta en [Quay.io](https://quay.io) (o acceso al registry interno de OpenShift)

### Paso 1 — Login en OpenShift

```bash
oc login --token=<TU_TOKEN> --server=https://<API_URL>:6443
```

O con usuario y contraseña:

```bash
oc login -u <usuario> -p <contraseña> https://<API_URL>:6443
```

### Paso 2 — Crear el proyecto (namespace)

```bash
oc new-project productos-demo
```

Si el proyecto ya existe:

```bash
oc project productos-demo
```

### Paso 3 — Subir la imagen al registry

#### Opción A — Quay.io (recomendada)

1. Crea un repositorio en https://quay.io con nombre `productos-api`.

2. Login en Quay con Podman:

```bash
podman login quay.io
```

3. Etiqueta y sube la imagen:

```bash
podman tag localhost/productos-api:latest quay.io/TU_USUARIO/productos-api:latest
podman push quay.io/TU_USUARIO/productos-api:latest
```

4. Edita [k8s/05-app-deployment.yml](k8s/05-app-deployment.yml) y reemplaza el valor de `image`:

```yaml
image: quay.io/TU_USUARIO/productos-api:latest
```

#### Opción B — Registry interno de OpenShift

1. Obtén la URL del registry interno:

```bash
REGISTRY=$(oc get route default-route -n openshift-image-registry --template='{{ .spec.host }}')
echo $REGISTRY
```

2. Login con Podman usando el token de OpenShift:

```bash
podman login -u $(oc whoami) -p $(oc whoami -t) $REGISTRY
```

3. Etiqueta y sube la imagen:

```bash
podman tag localhost/productos-api:latest $REGISTRY/productos-demo/productos-api:latest
podman push $REGISTRY/productos-demo/productos-api:latest
```

4. Edita [k8s/05-app-deployment.yml](k8s/05-app-deployment.yml):

```yaml
image: image-registry.openshift-image-registry.svc:5000/productos-demo/productos-api:latest
```

### Paso 4 — Aplicar los manifiestos

Despliega todos los recursos en orden:

```bash
oc apply -f k8s/
```

O uno por uno si prefieres control total:

```bash
oc apply -f k8s/01-secret.yml
oc apply -f k8s/02-postgres-pvc.yml
oc apply -f k8s/03-postgres-deployment.yml
oc apply -f k8s/04-postgres-service.yml
oc apply -f k8s/05-app-deployment.yml
oc apply -f k8s/06-app-service.yml
oc apply -f k8s/07-app-route.yml
```

### Paso 5 — Verificar el despliegue

Espera a que los pods estén listos:

```bash
oc get pods -n productos-demo -w
```

Debes ver algo como:

```
NAME                           READY   STATUS    RESTARTS
postgres-xxxxx                 1/1     Running   0
productos-api-xxxxx            1/1     Running   0
```

Ver logs de la aplicación:

```bash
oc logs -f deployment/productos-api -n productos-demo
```

### Paso 6 — Obtener la URL de la Route

```bash
oc get route productos-api -n productos-demo
```

La columna `HOST/PORT` muestra la URL pública. Ejemplo:

```
NAME            HOST/PORT                                              PATH   SERVICES       PORT
productos-api   productos-api-productos-demo.apps.cluster.example.com        productos-api  8080
```

### Paso 7 — Probar la API en OpenShift

```bash
# Obtener la URL de la Route
APP_URL=$(oc get route productos-api -n productos-demo -o jsonpath='{.spec.host}')

# Crear un producto
curl -X POST https://$APP_URL/productos \
  -H "Content-Type: application/json" \
  -d '{"nombre":"Monitor","descripcion":"Monitor 4K 27 pulgadas","precio":8500.00,"stock":25}'

# Listar productos
curl https://$APP_URL/productos

# Health check
curl https://$APP_URL/health
```

### Comandos útiles de administración

```bash
# Escalar la aplicación a 2 réplicas
oc scale deployment productos-api --replicas=2 -n productos-demo

# Actualizar la imagen tras un nuevo build
oc set image deployment/productos-api productos-api=quay.io/TU_USUARIO/productos-api:latest -n productos-demo

# Ver eventos del namespace
oc get events -n productos-demo --sort-by='.lastTimestamp'

# Eliminar todos los recursos del proyecto
oc delete -f k8s/

# Eliminar el proyecto completo
oc delete project productos-demo
```

---

## Estructura del proyecto

```
podman-openshift/
├── src/
│   ├── main/
│   │   ├── java/com/trixlan/
│   │   │   ├── Producto.java          # Entidad JPA
│   │   │   └── ProductoResource.java  # REST endpoints
│   │   ├── resources/
│   │   │   ├── application.properties
│   │   │   └── META-INF/resources/
│   │   │       └── index.html         # Página de documentación
│   │   └── docker/
│   │       └── Dockerfile.jvm         # Imagen JVM con UBI8
│   └── test/
│       └── java/com/trixlan/
│           └── ProductoResourceTest.java
├── k8s/
│   ├── 01-secret.yml               # Credenciales de BD
│   ├── 02-postgres-pvc.yml         # Almacenamiento persistente
│   ├── 03-postgres-deployment.yml  # Despliegue de PostgreSQL
│   ├── 04-postgres-service.yml     # Servicio interno de BD
│   ├── 05-app-deployment.yml       # Despliegue de la app
│   ├── 06-app-service.yml          # Servicio interno de la app
│   └── 07-app-route.yml            # Route pública (OpenShift)
├── docker-compose.yml              # Orquestación local con podman-compose
├── pom.xml
└── README.md
```

## Variables de entorno

| Variable | Valor por defecto | Descripción |
|----------|-------------------|-------------|
| `DB_URL` | `jdbc:postgresql://localhost:5432/productosdb` | URL JDBC de conexión |
| `DB_USER` | `postgres` | Usuario de la base de datos |
| `DB_PASSWORD` | `postgres` | Contraseña de la base de datos |
