# conviTEC
Proyecto 2 de Algoritmos y Estructuras de Datos I

ConviTEC simula una cadena de 4 tiendas de conveniencia en Costa Rica. Cada sede es una aplicación Java independiente, con sus propios datos y su propia página web, que se comunica con las demás **solo** por mensajes RabbitMQ.

| Código | Sede      | Página web             |
|--------|-----------|------------------------|
| LIB    | Liberia   | http://localhost:8081  |
| ALA    | Alajuela  | http://localhost:8082  |
| SJO    | San José  | http://localhost:8083  |
| LIM    | Limón     | http://localhost:8084  |

## Funcionalidades

Desde la página web de su sede, un dependiente puede:

- **Registrar pedidos** con uno o varios productos, aunque estén en otras sedes. El sistema reserva las unidades por mensajes, valida que haya ruta al destino y acepta o rechaza el pedido, explicando el motivo.
- **Consultar pedidos** pendientes de entrega y el historial completo, con filtro por estado.
- **Planificar entregas** paso a paso con Dijkstra, en las salidas de las 11:00 a. m. y las 3:00 p. m., y ver el recorrido en un mapa.
- **Consultar el inventario** de la sede, agregar unidades y ver el **catálogo global** con la disponibilidad en todas las sedes.
- **Ver estadísticas:** historial de ventas, producto estrella y pedidos de menor rendimiento.
- **Administrar las cuentas** de la sede, que protegen el acceso con inicio de sesión.

## Requisitos

- **Java 21 o superior** (`java -version`).
- **Maven 3.9+** (`mvn -version`). También sirve el Maven integrado de IntelliJ o de VS Code.
- **RabbitMQ 4** en **una** de las computadoras (el broker):
  - **Windows:** instale primero **Erlang** y después **RabbitMQ** (instaladores en rabbitmq.com → *Install: Windows*). Queda como servicio de Windows.
  - **macOS:** `brew install rabbitmq`.

Para comprobar que RabbitMQ está corriendo:

```powershell
Get-Service RabbitMQ          # Windows: debe decir Running (si no: Start-Service RabbitMQ, como administrador)
```
```bash
brew services start rabbitmq  # macOS
```

## Compilar y generar el jar

```bash
mvn clean test       # compila y corre las pruebas (327)
mvn clean package    # genera target/convitec-sede.jar (incluye todas las dependencias)
```

Las pruebas de integración con RabbitMQ (`MensajeriaRabbitIntegracionTest`, `IntegracionSedesRabbitTest`) se **saltan** (`Skipped`) si el broker no está corriendo en `localhost:5672`. Para correrlas todas, encienda RabbitMQ antes.

Para generar el jar sin correr las pruebas: `mvn package -DskipTests`.

## Ejecutar una sede

```bash
java -jar target/convitec-sede.jar SJO                                   # usa la configuración interna (localhost)
java -jar target/convitec-sede.jar ALA --config C:\convitec\sede-ALA.properties   # usa un archivo externo
```

- Sin `--config` se usa `src/main/resources/sedes/sede-<COD>.properties` (broker en `localhost`, usuario `guest`).
- Con `--config` se usa un archivo externo: así, en otra computadora se cambia `rabbit.host` sin recompilar. El código de la sede siempre va **primero**.
- Cada sede debe correr **una sola vez** en todo el grupo. Para abrir varias en la misma computadora, use una terminal por sede.
- Si el broker no está disponible, la sede muestra un mensaje con el host y el puerto y termina con código 1.

Al arrancar, la consola muestra la dirección de la página: `Interfaz web lista: http://localhost:8083`.

### Primera vez: crear la cuenta

Cada sede tiene **sus propias cuentas**. Si una sede todavía no tiene ninguna, al arrancar muestra un **código de acceso** de un solo uso (vence en 60 minutos):

```
Esta sede todavía no tiene cuentas para la web.
Abra http://localhost:8083 y use este código de acceso para crear la primera:

    4829-1375
```

En la página, escriba ese código y cree la primera cuenta. Después, desde la sección **Cuentas**, se crean las cuentas de las demás personas de la sede. Si nadie recuerda su contraseña, escriba `codigo-acceso` en la consola de la sede para obtener un código nuevo y use *"¿No puede entrar?"* en la página.

### Datos de cada sede

Cada sede guarda su información en la carpeta configurada en `datos.carpeta` (por defecto `datos/<COD>/`), y la recupera al reiniciar:

| Archivo | Contenido |
|---|---|
| `catalogo.json` | Productos y último stock conocido de las otras sedes |
| `inventario.json` | Existencias y reservas de esta sede |
| `pedidos.json` | Pedidos y su consecutivo |
| `ventas.json` | Ventas registradas al entregar |
| `liberaciones-pendientes.json` | Reservas remotas por liberar si la sede se cerró a mitad de un pedido |
| `acceso/cuentas.json` | Cuentas de la página (las contraseñas se guardan cifradas con PBKDF2) |

Si el catálogo y el inventario no existen, se usa el stock inicial del proyecto (**B01 "Bebida" solo tiene stock inicial en Limón**). Los JSON se reemplazan mediante archivos temporales y movimiento atómico; un archivo dañado se aparta y la sede continúa con estado vacío para ese archivo. La carpeta `datos/` está en `.gitignore`: no se sube al repositorio.

Las liberaciones remotas pendientes se registran antes de solicitar cada reserva, y el pedido se guarda como `EN_PROCESO`. Si la sede reinicia, cancela esos pedidos, libera las reservas locales y reenvía las remotas hasta recibir el acuse (`RESPUESTA_LIBERACION`).

## Uso de la página web

### Iniciar sesión y elegir la sede

La pantalla de inicio de sesión muestra las cuatro sedes. Las que están abiertas **en esta computadora** aparecen activas; las demás, en gris. Elegir otra sede abre su página para iniciar sesión allá. La sesión se cierra después de **30 minutos sin uso**, y tras varios intentos fallidos hay que esperar antes de volver a probar.

### Pantallas

| Pantalla | Para qué sirve |
|---|---|
| **Inicio** | Resumen del día: pedidos por entregar, pedidos registrados, ventas y producto estrella |
| **Nuevo pedido** | En 3 pasos: elegir productos y cantidades, elegir el punto de entrega y confirmar. Muestra si el pedido fue aceptado o rechazado, y por qué |
| **Pedidos** | *Por entregar* e *Historial* (con filtro por estado). Cada pedido muestra sus productos, las sedes que los aportan y su total. Botón **Actualizar** |
| **Entregas** | Elegir la salida, **calcular el siguiente punto de entrega** (Dijkstra) y ver el recorrido en el mapa. Cada parada registra las ventas. También hay una vista previa del recorrido completo y una consulta de rutas |
| **Inventario** | Productos de la sede (con **Agregar unidades**) y **Catálogo global** con la cantidad en cada sede. Se actualiza solo cada 30 segundos |
| **Estadísticas** | Historial de ventas por fechas, producto estrella, ranking de productos y peores pedidos (₡ / minuto) |
| **Cuentas** | Crear cuentas, cambiar contraseñas y activar o desactivar cuentas de esta sede. Toda acción pide la contraseña de quien la hace |

La página funciona en computadora y en celular.

### API REST

La página se comunica con la sede por una API REST en JSON. Todas las rutas, salvo `/api/acceso/...`, exigen sesión iniciada.

| Método y ruta | Qué hace |
|---|---|
| `GET /api/acceso` · `POST /api/acceso/entrar` · `POST /api/acceso/salir` · `POST /api/acceso/codigo` | Estado de la sesión, entrar, salir y usar el código de acceso |
| `GET /api/sede` · `GET /api/resumen` | Datos de la sede y resumen del día |
| `GET /api/inventario` · `POST /api/inventario/agregar` · `GET /api/catalogo` | Inventario local, agregar unidades y catálogo global |
| `GET /api/pedidos?estado=` · `POST /api/pedidos` | Consultar y registrar pedidos |
| `GET /api/grafo` · `GET /api/ruta?destino=` | Mapa de la red y ruta más corta desde la sede |
| `GET /api/entregas` · `POST /api/entregas/iniciar` · `POST /api/entregas/siguiente` · `POST /api/entregas/vista-previa` | Salida del vehículo paso a paso y recorrido completo |
| `GET /api/estadisticas?desde=&hasta=&peores=` | Historial de ventas, producto estrella y peores pedidos |
| `GET /api/cuentas` · `POST /api/cuentas` · `POST /api/cuentas/estado` · `POST /api/cuentas/clave` | Sección Cuentas |

## Comandos de la consola

Además de la página, cada sede se puede manejar desde la consola donde se ejecuta:

| Comando | Qué hace |
|---|---|
| `ayuda` | Muestra los comandos |
| `stock` | Inventario de esta sede (disponible y reservado) |
| `catalogo` | Último stock conocido de las otras sedes |
| `agregar <codigo> <cantidad>` | Agrega unidades y avisa a las otras sedes |
| `reservar <SEDE> <idPedido> <codigo> <cantidad>` | Pide una reserva a otra sede y espera la respuesta |
| `confirmar <SEDE> <idPedido> <codigo>` | Confirma la reserva (la otra sede descuenta y avisa su stock nuevo) |
| `liberar <SEDE> <idPedido> <codigo>` | Libera la reserva (la otra sede devuelve las unidades) |
| `ruta <destino>` | Tiempo mínimo y camino desde esta sede (Dijkstra) |
| `entregar <11:00\|15:00> <id>:<destino> ...` | Planifica el recorrido de entregas |
| `codigo-acceso` | Genera un código para crear una cuenta o recuperar el acceso a la página |
| `salir` | Cierra la sede |

Los nombres con espacio se escriben **entre comillas** (`ruta "San José"`) o con **guion bajo** (`ruta San_José`). Las tildes son opcionales: `San_Jose`, `Limon` y `Paraiso` también funcionan.

> En Windows, si las tildes se ven mal en la consola, ejecute antes `chcp 65001`.

## Despliegue en 2 computadoras

El enunciado pide que las cuatro sedes corran en al menos dos computadoras. Ejemplo probado: **RabbitMQ y las sedes SJO y LIB en la computadora 1** (Windows); **ALA y LIM en la computadora 2**.

### a) Red

Conecte las dos computadoras al **hotspot de un celular**. La red del TEC puede aislar las computadoras entre sí y bloquear el puerto 5672.

### b) Crear un usuario que no sea guest (computadora 1)

El usuario `guest` **solo funciona desde la misma computadora**. Abra **"RabbitMQ Command Prompt (sbin dir)"** como administrador y ejecute:

```bat
rabbitmqctl add_user convitec <clave>
rabbitmqctl set_permissions -p / convitec ".*" ".*" ".*"
rabbitmqctl list_users
```

Use una clave **solo con letras y números**: la consola de Windows altera símbolos como `^`, `%`, `&` o `!`. Para comprobarla: `rabbitmqctl authenticate_user convitec <clave>` (debe decir *Success*).

Si `rabbitmqctl` falla con *"TCP connection succeeded but Erlang distribution failed"*, la "llave" (Erlang cookie) del servicio y la de su usuario no coinciden. Cópiela en PowerShell como administrador y vuelva a intentar:

```powershell
Copy-Item "C:\Windows\System32\config\systemprofile\.erlang.cookie" "$env:USERPROFILE\.erlang.cookie" -Force
```

### c) Abrir el puerto en el firewall (computadora 1)

En PowerShell como administrador:

```powershell
New-NetFirewallRule -DisplayName "RabbitMQ ConviTEC" -Direction Inbound -Protocol TCP -LocalPort 5672 -Action Allow -Profile Any
```

`-Profile Any` hace que la regla aplique aunque Windows marque la red Wi-Fi como pública. Para quitarla después: `Remove-NetFirewallRule -DisplayName "RabbitMQ ConviTEC"`.

### d) IP de la computadora 1

```powershell
ipconfig    # "Adaptador de LAN inalámbrica Wi-Fi" → "Dirección IPv4", por ejemplo 192.168.43.20
```

La IP puede cambiar cada vez que se conecta al hotspot: revísela el día de la demostración.

### e) Probar la conexión (computadora 2)

```powershell
Test-NetConnection 192.168.43.20 -Port 5672
```

Debe decir `TcpTestSucceeded : True`.

### f) Configurar y ejecutar las sedes (computadora 2)

1. Copie `src/main/resources/sedes/sede-ALA.properties` a, por ejemplo, `C:\convitec\sede-ALA.properties`.
2. Cambie:
   ```properties
   rabbit.host=192.168.43.20
   rabbit.usuario=convitec
   rabbit.clave=<clave>
   ```
   Si prefiere no escribir la clave en el archivo, use la variable de entorno `CONVITEC_RABBIT_CLAVE`, que reemplaza a `rabbit.clave` (`$env:CONVITEC_RABBIT_CLAVE="<clave>"` en PowerShell).
3. Ejecute:
   ```bash
   java -jar target/convitec-sede.jar ALA --config C:\convitec\sede-ALA.properties
   ```
   En **IntelliJ**: *Run → Edit Configurations → + → Application*, con *Main class* `cr.ac.tec.convitec.app.Main`, *Program arguments* `ALA --config C:\convitec\sede-ALA.properties` y *Working directory* la carpeta del proyecto.
4. La primera línea de la consola debe decir `rabbit convitec@<IP de la computadora 1>`.

Haga lo mismo con LIM. En la computadora 1, SJO y LIB se ejecutan con la configuración interna (`localhost` y `guest`).

### Si el broker está en una Mac

Homebrew deja RabbitMQ escuchando **solo en 127.0.0.1**. Comente la línea `NODE_IP_ADDRESS=127.0.0.1` de `/opt/homebrew/etc/rabbitmq/rabbitmq-env.conf` y reinicie con `brew services restart rabbitmq`. El usuario se crea igual (paso b, con `rabbitmqctl` en la terminal), la IP se obtiene con `ipconfig getifaddr en0` y en *Ajustes del Sistema → Red → Firewall* hay que permitir las conexiones entrantes de RabbitMQ (`beam.smp`).

## Guion de la demostración

Con las cuatro sedes abiertas en dos computadoras:

1. **Stock de la otra computadora:** en cualquier sede, *Inventario → Catálogo global* muestra las cantidades de las cuatro sedes.
2. **Cambio en vivo:** en San José, *Inventario → Agregar unidades → Café, 5*. En Alajuela, el catálogo global muestra el nuevo valor en unos segundos.
3. **Pedido con productos de otra sede:** en Alajuela, *Nuevo pedido → Sándwich, 2 → Heredia*. Se acepta y el detalle indica *"Lo aporta: San José"*; en San José baja el stock de Sándwich.
4. **Pedido rechazado:** en Alajuela, *Sándwich, 50* → se rechaza con el motivo y no se descuenta nada.
5. **Ruta inalcanzable:** en Liberia, un pedido a Cartago se rechaza: Liberia y Cañas están aisladas del resto del grafo.
6. **Entregas:** en Alajuela, *Entregas → Iniciar salida → Calcular siguiente punto de entrega*, hasta terminar. Cada parada registra las ventas, que aparecen en *Estadísticas*.
7. **Sede que no responde:** cierre Limón (`salir`) y pida *Bebida* desde San José: después de unos 5 segundos se rechaza con *"no respondió"*.

## Solución de problemas

| Síntoma | Causa probable | Solución |
|---|---|---|
| `No se pudo conectar a RabbitMQ ... Connection refused` | El broker no está corriendo, la IP es incorrecta o el firewall bloquea el puerto | `Get-Service RabbitMQ`; revise `rabbit.host` y el paso c |
| `ACCESS_REFUSED` / `Login was refused` | Se usa `guest` desde otra computadora, o la clave no coincide | Use el usuario `convitec` (paso b), compruebe la clave con `authenticate_user` y revise `CONVITEC_RABBIT_CLAVE` |
| `rabbitmqctl`: *Erlang distribution failed* | La Erlang cookie del servicio y la del usuario son distintas | Copie la cookie (paso b) |
| `Test-NetConnection` falla | Firewall o red que aísla equipos | Regla del paso c y hotspot (paso a) |
| `Código de sede desconocido: '--config'` | El código de la sede no va primero | `ALA --config C:\convitec\sede-ALA.properties` |
| `<Sede> no respondió a tiempo` | Esa sede no está corriendo o está en otro broker | Inicie la sede y verifique que todas usan el mismo `rabbit.host` |
| El catálogo global muestra datos incompletos | Una sede está abierta dos veces, o alguna no está conectada | Cada sede debe correr una sola vez; reinicie las sedes para que publiquen su stock |
| `El puerto 8083 ya está en uso` | Ya hay otra instancia de esa sede abierta | Ciérrela con `salir` |
| La página se ve desactualizada | El navegador guardó la versión anterior | Recargue con **Ctrl + F5** |
| Tildes raras en la consola de Windows | La consola no está en UTF-8 | `chcp 65001` antes de ejecutar |

## Documentación de diseño

| Documento | Contenido |
|---|---|
| [DI1 — Requerimientos](docs/diseno/DI1-requerimientos.md) | Necesidades, requerimientos funcionales y no funcionales |
| [DI2 — Alternativas](docs/diseno/DI2-DI4-alternativas.md) | Alternativas para la estructura del catálogo y su comparación |
| [DI3 — Diseño de la solución](docs/diseno/DI3-diseno-solucion.md) | Decisiones de diseño, arquitectura y secuencias |
| [DI4 — Validación](docs/diseno/DI4-validacion.md) | Validación de cada requerimiento con su evidencia |
| [Diagrama UML de clases](docs/diseno/UML-clases.md) | Clases principales y sus relaciones |

## Estructura

| Paquete | Contenido |
|---|---|
| `app` | Arranque de la sede (`Main`, `Sede`) y consola |
| `config` | Configuración de cada sede (`.properties`) |
| `catalogo` | Catálogo global e inventario local con árbol AVL propio |
| `estructuras` | Estructuras de datos propias (árbol AVL) |
| `pedidos` | Registro de pedidos con reservas entre sedes |
| `grafo` | Grafo con matriz de adyacencia, MinHeap y Dijkstra |
| `rutas` | Planificador de entregas y salidas diarias |
| `entregas` | Registro de entregas como ventas |
| `estadisticas` | Historial, producto estrella, peores pedidos y MergeSort propio |
| `modelo` | Producto, Existencia, Pedido, Venta y sus detalles |
| `mensajeria` | Mensajes y transporte RabbitMQ |
| `persistencia` | Guardado y recuperación de los archivos JSON de cada sede |
| `acceso` | Cuentas, contraseñas cifradas y sesiones de la página |
| `web` | Servidor web, API REST y controladores de la página |
| `servicios` | Interfaces entre los módulos |
| `demo` | Inventario y catálogo de demostración, usados solo en pruebas |
