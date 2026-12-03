# DI3 — Diseño de la solución

ConviTEC simula una cadena de 4 tiendas de conveniencia: Liberia (LIB), Alajuela (ALA), San José (SJO) y Limón (LIM). Cada sede es una **aplicación Java independiente**, con sus propios archivos, y se comunica con las demás **solo por mensajes RabbitMQ**. Las 4 sedes se ejecutan en al menos 2 computadoras conectadas al mismo broker.

Este documento explica el diseño y las decisiones que lo justifican. Los requerimientos se citan con los códigos del [DI1](DI1-requerimientos.md) (RF-xx y RNF-xx). Los diagramas están en archivos aparte:

| Documento | Contenido |
|---|---|
| [arquitectura.md](arquitectura.md) | Componentes de una sede, despliegue en 2 computadoras, topología de RabbitMQ y dependencias entre paquetes |
| [secuencias.md](secuencias.md) | Pedido exitoso entre 2 sedes, rechazo por stock, rechazo por ruta, timeout y salida de entregas paso a paso |
| [clases-persona3.md](clases-persona3.md) | Diagramas de clases detallados de `grafo`, `rutas`, `modelo` (ventas), `entregas`, `estadisticas`, `mensajeria`, `config` y `app` |
| [UML-clases.md](UML-clases.md) | Diagrama UML de clases de todo el sistema |
| [DI2-DI4-alternativas.md](DI2-DI4-alternativas.md) | Alternativas para la estructura del catálogo (árbol AVL frente a árbol B) y su comparación |

**Estado.** Todo el sistema está implementado y probado, con 327 pruebas JUnit sin fallas: el grafo, Dijkstra, el planificador de entregas, las ventas, las estadísticas, la mensajería, la configuración y el arranque (Persona 3); el catálogo, el inventario, los pedidos y la persistencia (Persona 2); y la interfaz web, la API REST y el control de acceso (Persona 1). La validación de cada requerimiento está en el [DI4](DI4-validacion.md).

## Organización

El código está en `cr.ac.tec.convitec`, separado por responsabilidad:

| Paquete | Responsabilidad |
|---|---|
| `grafo` | Mapa de rutas (matriz de adyacencia), carga de `rutas.json` y Dijkstra |
| `rutas` | Planificador de entregas y salidas diarias |
| `modelo` | Producto, Existencia, Pedido, DetallePedido, Venta y DetalleVenta |
| `entregas` | Convierte las entregas en ventas y las guarda |
| `estadisticas` | Historial, producto estrella, peores pedidos y MergeSort propio |
| `mensajeria` | Formato de mensajes y transporte RabbitMQ |
| `config` | Configuración de cada sede |
| `catalogo` | Catálogo global e inventario local, indexados con un árbol AVL propio |
| `estructuras` | Estructuras de datos propias (árbol AVL) |
| `pedidos` | Registro de pedidos con reservas en la sede local y en las otras sedes |
| `persistencia` | Guardado atómico y recuperación de los archivos JSON de cada sede |
| `servicios` | Interfaces (contratos) entre los módulos de las integrantes |
| `demo` | Inventario y catálogo de demostración, usados solo en pruebas |
| `app` | Arranque (`Main`, `Sede`) y consola de prueba |
| `web` | Servidor HTTP, API REST, controladores de cada pantalla y archivos de la página (`src/main/resources/web`) |
| `acceso` | Cuentas, contraseñas cifradas, código de acceso y sesiones de la página |

## Decisiones de diseño

### 1. Matriz de adyacencia para el grafo
**Requerimiento:** RNF-05 (grafo no dirigido y ponderado con matriz de adyacencia) y RF-14.

`Grafo` guarda los tiempos en `int[][] matriz`, los nombres en `String[] nombres` y el id de cada ruta en `String[][] idsRuta`. Como el grafo es no dirigido, cada ruta se escribe en `[i][j]` y en `[j][i]`. La ausencia de ruta se representa con `SIN_CONEXION = Integer.MAX_VALUE`, y la diagonal vale 0. Con 13 ubicaciones, la matriz ocupa 169 celdas y `getPeso(i, j)` responde en O(1). Los arreglos crecen duplicando su tamaño si se agregan ubicaciones. Para que "san jose" encuentre a "San José", las búsquedas ignoran tildes, mayúsculas y espacios extra. `CargadorGrafo` lee `rutas.json` con Gson, directo a arreglos, y rechaza ids repetidos, rutas duplicadas, tiempos menores o iguales a 0 y rutas de una ubicación a sí misma.

### 2. Dijkstra O(V²) con arreglos
**Requerimiento:** RNF-07 (Dijkstra propio) y RNF-03 (sin colecciones de Java).

`Dijkstra.calcular` usa tres arreglos (`dist[]`, `previo[]` y `visitado[]`), y en cada paso busca de forma lineal el vértice no visitado más cercano. Eso cuesta O(V²): con V = 13 son unas 169 comparaciones por ejecución, una cantidad despreciable. Una cola de prioridad daría O((V+E) log V), pero no se puede usar `PriorityQueue` y un heap propio agregaría código y riesgo sin ninguna ganancia práctica en un grafo de este tamaño. El algoritmo termina antes si el vértice más cercano es inalcanzable, y **nunca suma sobre `SIN_CONEXION`**, para evitar el desbordamiento. El resultado, `ResultadoDijkstra`, guarda las distancias y los previos hacia **todos** los vértices, y reconstruye cualquier camino recorriendo `previos[]` hacia atrás.

### 3. Destino más cercano y Dijkstra de nuevo tras cada entrega
**Requerimiento:** RF-15, RF-16 y RNF-07 (Dijkstra se ejecuta de nuevo tras cada entrega desde la ubicación actual).

`PlanificadorEntregas` aplica un algoritmo voraz:
1. Ejecuta Dijkstra desde la ubicación actual.
2. Elige el pendiente de menor tiempo.
3. Entrega y mueve el vehículo a ese destino.
4. Vuelve a ejecutar Dijkstra desde ahí.

Dijkstra se ejecuta **una vez por parada**, no una vez por cada pedido, porque `ResultadoDijkstra` ya trae las distancias a todos los destinos. Si hay un empate, gana el pedido que aparece primero en el arreglo de pendientes, para que el resultado sea predecible. El vehículo no regresa a la sede. Los destinos inalcanzables se detectan al iniciar, con el primer Dijkstra: como el grafo es no dirigido, lo que no se alcanza desde la sede tampoco se alcanza desde ningún punto del recorrido. Esos pedidos quedan en `idsNoAlcanzables`, cada uno con su explicación (por ejemplo, "No hay ruta de Liberia a Cartago"), y no se lanza ninguna excepción. El algoritmo no garantiza el recorrido global más corto, y el enunciado lo acepta. Se ofrece paso a paso (`calcularSiguienteEntrega`) y completo (`planificarRecorridoCompleto`); el modo completo reutiliza el paso a paso.

### 4. Entregas agrupadas por destino
**Requerimiento:** RF-17 (entregar juntos los pedidos del mismo destino).

Si varios pedidos van al mismo destino, se entregan en la **misma** `ParadaEntrega` (`idsPedidos` contiene todos). Así no aparecen paradas de tramo 0 repetidas, y el tiempo de traslado de esos pedidos es el mismo.

### 5. El tiempo acumulado como tiempo de traslado
**Requerimiento:** RF-24 (peores pedidos, con rendimiento = monto ÷ tiempo de traslado) y RF-18.

El tiempo de traslado de un pedido es el `tiempoAcumulado` de su parada: los minutos desde que el vehículo salió de la sede hasta esa entrega, no solo el último tramo. Así, un pedido que espera al final del recorrido refleja todo lo que tardó. Un pedido entregado en la propia sede tiene tiempo 0, y para el rendimiento se cuenta como 1 minuto, para no dividir entre cero.

### 6. La venta se crea al entregar
**Requerimiento:** RF-21 (registrar la venta con productos, cantidades, precio, monto, fecha y sede).

Un pedido se convierte en `Venta` cuando se **entrega**, no cuando se registra. `ServicioEntregas.registrarParada` pide el detalle a `IGestorPedidos` y crea una `Venta` con `idVenta = "V-" + idPedido`, `tiempoTraslado` = tiempo acumulado de la parada y `montoTotal` = suma de los subtotales. Después guarda la venta en `IRepositorioVentas` y marca el pedido como entregado. Cada parada es **todo o nada**: primero valida y crea todas sus ventas, y guarda solo si todas están bien. Las ventas no se duplican (`buscarPorIdPedido`). `Venta` y `DetalleVenta` son inmutables y validan sus datos.

### 7. MergeSort propio y estable
**Requerimiento:** RNF-06 (ordenamiento propio, sin `sort()`), RF-22, RF-23 y RF-24.

`Ordenamiento.ordenar` es un MergeSort genérico que recibe un `Comparador<T>` propio (no `java.util.Comparator`) y devuelve un arreglo nuevo, sin modificar el original. Se eligió MergeSort por dos razones:
- Es **O(n log n) en el peor caso**. QuickSort puede degradarse a O(n²) con datos ya ordenados, y el historial de ventas casi siempre llega ordenado por fecha.
- Es **estable**: dos elementos iguales conservan su orden. Eso hace predecibles los desempates.

`ServicioEstadisticas` lo usa con tres comparadores:
- **Historial:** fecha descendente, y si empatan, `idVenta`.
- **Ranking y producto estrella:** monto descendente, luego más unidades, luego código.
- **Peores pedidos:** rendimiento ascendente, luego más tiempo de traslado, luego `idPedido`.

### 8. Topología de RabbitMQ
**Requerimiento:** RNF-09, RNF-10 y RNF-11 (sedes independientes que se comunican solo por mensajes) y RF-05.

La topología está definida en `TopologiaRabbit`:
- **Exchange directo `convitec.directo`**: cada sede tiene la cola `convitec.sede.COD`, enlazada con la routing key = su código. Los mensajes dirigidos a una sede (`SOLICITAR_RESERVA`, `CONFIRMAR_RESERVA` y `LIBERAR_RESERVA`) llegan solo a ella.
- **Exchange fanout `convitec.stock`**: cada sede tiene la cola `convitec.stock.COD`. Una `ACTUALIZACION_STOCK` llega a **todas** sin que el emisor tenga que conocerlas.
- **Colas de sede durables**, no exclusivas y sin autoDelete. RabbitMQ 4 no permite colas no durables compartidas, y además así una sede apagada no pierde los mensajes que le enviaron.
- **Cola de respuestas exclusiva**, con nombre generado por el servidor. Va en `replyTo`, por lo que cada sede recibe solo sus respuestas, y se borra sola al desconectarse. Si la conexión se recupera sola, `MensajeriaRabbit` actualiza el nombre de esta cola.

Ninguna sede lee los archivos de otra: todo lo que una sede necesita de otra viaja como `Mensaje` en JSON.

### 9. Protocolo reservar → confirmar o liberar
**Requerimiento:** RF-04, RF-07, RF-09 y RNF-20 (consistencia del inventario entre sedes).

Un pedido con productos de otras sedes sigue un protocolo en dos fases:
1. **Reservar** en cada sede (`solicitarReserva`). La sede aparta las unidades, y ningún otro pedido las puede tomar.
2. Si **todas** las reservas salieron bien y `existeRuta` da true, se **confirman** todas (`confirmarReserva`). La sede descuenta definitivamente y difunde su stock nuevo (`ACTUALIZACION_STOCK`) para que cada sede actualice su `ICatalogoGlobal`.
3. Si **algo** falla (falta de stock, sede sin respuesta o destino inalcanzable), se **liberan** todas las reservas hechas (`liberarReserva`) y se rechaza el pedido con el motivo.

`IInventarioLocal.confirmar` y `liberar` deben ser **idempotentes**, para que un mensaje repetido o tardío no descuente ni devuelva dos veces. La orquestación del pedido es de la Persona 2 (servicio de pedidos), y la mensajería ofrece las operaciones.

### 10. Timeouts y expiration
**Requerimiento:** RF-09 y RNF-15 (manejo de errores de comunicación: sede caída o sin respuesta).

- `solicitarReserva` **espera** la respuesta hasta `reserva.timeoutMs` (5000 ms). La espera la hace `RespuestasPendientes` con `synchronized`, `wait` y `notifyAll`, sin `CompletableFuture` ni colecciones concurrentes.
- Si el tiempo se vence, devuelve `exito = false` con "Sede no respondió a tiempo", y nunca lanza excepciones por problemas de red.
- La solicitud lleva **`expiration` = timeout**, para que una solicitud vieja no aparte unidades tarde.
- Un `LIBERAR_RESERVA` enviado después de un timeout llega a la misma cola, detrás de la solicitud (FIFO). Por eso se procesa **después**, o la solicitud ya venció.
- Las respuestas tardías se ignoran (`completar` devuelve false).

El detalle está en el [diagrama de secuencia d](secuencias.md#d-una-sede-que-no-responde-timeout).

### 11. Mensajes con ack manual
**Requerimiento:** RNF-10 y RNF-15 (robustez ante mensajes mal formados).

Las colas se consumen con `autoAck = false`, y `basicAck` se hace **después** de procesar el mensaje, con `basicQos(1)`. Así cada sede procesa un mensaje a la vez y en orden, lo que el punto 10 necesita. Un mensaje mal formado, sin tipo o dirigido a otra sede se registra en `System.err` y se confirma (ack) igual, para que un mensaje malo no tumbe la sede ni se reintente sin fin. `ProcesadorMensajes` no conoce RabbitMQ (recibe un `Mensaje` y devuelve la respuesta), así que su lógica se prueba sin broker. Para publicar se usa un canal separado protegido con `synchronized`, porque un `Channel` no es seguro entre hilos, y las respuestas usan su propio canal, para que una espera no bloquee su entrega.

### 12. Configuración por `.properties` sin `java.util.Properties`
**Requerimiento:** RNF-09 (ejecución en al menos 2 computadoras) y RNF-03 (sin colecciones de Java).

Cada sede tiene su archivo `sedes/sede-COD.properties`, con código, nombre, puerto HTTP, host, puerto, usuario y clave de RabbitMQ, timeout y carpeta de datos. `ConfigSede` lo lee con un lector propio en UTF-8, por dos razones:
- `java.util.Properties` es un `Hashtable`, es decir, una colección.
- `Properties` lee en ISO-8859-1, lo que dañaría "San José" y "Limón".

Para desplegar en otra computadora se usa `--config` con un archivo externo, y se cambia `rabbit.host` sin recompilar. La variable de entorno `CONVITEC_RABBIT_CLAVE` reemplaza la clave, para que la clave real no se suba al repositorio.

### 13. Contratos en `servicios` para desacoplar a las 3 integrantes
**Requerimiento:** RNF-01 (programación orientada a objetos) y RNF-02 (separación entre interfaz, lógica, estructuras y persistencia).

Los módulos se conectan solo por interfaces:
- **Contratos que implementa la Persona 2:** `IInventarioLocal`, `ICatalogoGlobal`, `IGestorPedidos` e `IRepositorioVentas`.
- **Servicios para la Persona 1:** `IMensajeria`, `IServicioRutas` e `IServicioEstadisticas`.

Así cada integrante pudo avanzar sin esperar a las otras: mientras el código de la Persona 2 no existía, se usaron implementaciones de demostración (paquete `demo`) y objetos falsos en las pruebas. Hoy todo se conecta en un solo punto, `Sede.conInventarioReal`, que recupera el catálogo, el inventario, los pedidos y las ventas desde los archivos de la sede antes de conectar la mensajería, y `SedeArranqueTest` verifica que la sede arranque y se restaure correctamente. Las clases de `demo` se conservan solo para algunas pruebas. Quedan cuatro ciclos entre paquetes (tres entre `servicios` y los paquetes que lo implementan, y uno entre `catalogo` y `estructuras`); en [arquitectura.md](arquitectura.md#c-paquetes-y-dependencias) se explica su causa y cómo resolverlos.

### 14. Sin colecciones de Java
**Requerimiento:** RNF-03 (sin colecciones de Java) y RNF-06 (sin ordenamientos de librería).

Todo se implementa con arreglos nativos:
- Las estructuras que crecen duplican su tamaño y copian los elementos a mano (`Grafo`, `RepositorioVentasMemoria`, `RespuestasPendientes` y los acumuladores de `ServicioEstadisticas`).
- El catálogo, el inventario, las reservas, las cuentas y las sesiones se indexan con el árbol AVL propio (`catalogo.AVLTree` y `estructuras.ArbolAVL`).
- Las búsquedas en el grafo y en las ventas son lineales, porque con 13 ubicaciones y las ventas de una sede bastan.
- Gson deserializa a arreglos (`RutaDTO[]`), nunca a `List`.
- Los getters de arreglos devuelven copias, para mantener la inmutabilidad.

El código no importa ninguna colección de `java.util` (`List`, `Map`, `Set`, `Queue`…). Las pocas importaciones de ese paquete son utilidades que no almacenan elementos:
- `TimeoutException`, una excepción del cliente de RabbitMQ que hay que atrapar;
- `Base64` y `Locale`, para codificar las contraseñas cifradas y normalizar los nombres de usuario;
- `Predicate` y `Supplier`, interfaces funcionales para pasar una validación o un generador como parámetro;
- `ScheduledExecutorService`, que reintenta cada 5 segundos las liberaciones pendientes en un hilo aparte;
- en `MinHeap`, `Arrays.copyOf` para agrandar su arreglo, y `Comparator`, `Objects` y `NoSuchElementException`.

## Interfaz web, API REST y acceso (Persona 1)

Cada sede sirve su propia página web desde el mismo programa Java, en su puerto (LIB 8081, ALA 8082, SJO 8083, LIM 8084). La página no guarda datos: todo lo pide a la API REST de su sede, y la API usa los servicios reales de esa sede (inventario, pedidos, rutas, entregas y estadísticas). Así se mantiene la separación en capas: interfaz (página) → API (paquete `web`) →lógica de negocio (servicios) → estructuras y persistencia.

```mermaid
flowchart LR
    N["Navegador<br/>(HTML, CSS y JavaScript)"] -- "HTTP + JSON<br/>cookie de sesión" --> F
    subgraph S["Programa de una sede"]
        subgraph W["Paquete web"]
            F["FiltroSesion<br/>sesión y encabezado X-ConviTEC"] --> M["ManejadorApi<br/>errores → códigos HTTP"]
            M --> CA["ControladorAcceso"]
            M --> CI["ControladorInventario"]
            M --> CP["ControladorPedidos"]
            M --> CE["ControladorEntregas"]
            M --> CS["ControladorEstadisticas"]
        end
        CA --> SA["ServicioAcceso<br/>(paquete acceso)"]
        CI --> SI["ServicioInventario"]
        CP --> SP["ServicioPedidos"]
        CE --> SR["ServicioRutas"]
        CE --> SE["ServicioEntregas"]
        CS --> SES["ServicioEstadisticas"]
        SA --> D[("datos/COD/<br/>archivos JSON")]
        SI --> D
        SP --> D
        SE --> D
        SP -- "reservas" --> R["RabbitMQ"]
        SI -- "stock" --> R
    end
```

Flujo de un pedido registrado desde la página:

```mermaid
sequenceDiagram
    actor U as Dependiente
    participant P as Página (nuevo-pedido.js)
    participant F as FiltroSesion
    participant C as ControladorPedidos
    participant S as ServicioPedidos
    participant Q as RabbitMQ / otras sedes
    U->>P: Elige productos, cantidades y destino
    P->>P: Valida cantidades (1 a 1000) y que haya destino
    P->>F: POST /api/pedidos (cookie + X-ConviTEC: 1)
    F->>F: ¿Sesión válida? ¿Encabezado de la página?
    F->>C: Continúa (o 401 / 403)
    C->>C: Valida destino en el grafo y las líneas
    C->>S: registrarPedido(destino, líneas)
    S->>Q: Reserva en las sedes que aportan (decisión 9)
    Q-->>S: Reservado / rechazado / sin respuesta
    S-->>C: ResultadoPedido (aceptado o motivo)
    C-->>P: 200 JSON { aceptado, pedido, motivo }
    P-->>U: "Pedido aceptado" o "Pedido rechazado" con el motivo
```

### 15. Servidor HTTP del JDK y API REST con JSON
**Requerimiento:** RNF-01, RNF-02, RNF-15 y RNF-17.

El servidor usa `com.sun.net.httpserver`, que viene incluido en el JDK. Se descartó un framework como Spring Boot porque agrega decenas de dependencias, cambia la forma de arrancar el programa y no aporta nada que este proyecto necesite: la API tiene unas 20 rutas, todas sencillas. `ServidorWeb` registra cada ruta con su controlador, y `ManejadorApi` concentra lo que es común a todas:
- revisa que la ruta sea exacta y que el método esté permitido (404 y 405);
- convierte las excepciones del backend en códigos HTTP: dato inválido → 400, sin sesión → 401, sin permiso → 403, conflicto → 409, ubicación inexistente → 422, demasiados intentos → 429, RabbitMQ caído → 503 y cualquier otro error → 500;
- responde siempre en JSON con la misma forma, `{ "estado": 400, "error": "…" }`, con el mensaje ya escrito para la persona que usa la página.

El servidor atiende **una petición a la vez** (un solo hilo). Así, los servicios con estado, como la salida del vehículo paso a paso, nunca reciben dos peticiones al mismo tiempo, y la consola de la sede sigue funcionando en su propio hilo. Con el volumen de una sede, una petición a la vez es suficiente. Los datos se convierten a JSON con Gson, siempre desde y hacia arreglos, nunca a colecciones (RNF-03).

### 16. Página sin frameworks, servida por la propia sede
**Requerimiento:** RNF-02, RNF-21, RNF-24 y RNF-25.

La página está hecha con HTML, CSS y JavaScript estándar, sin React ni herramientas de compilación. Los archivos van dentro del `.jar` (`src/main/resources/web`) y los sirve `RecursosEstaticos`, que impide pedir archivos fuera de esa carpeta. Así, la sede no necesita instalar nada más: con Java basta.

Cada pantalla es un módulo de JavaScript (`inventario.js`, `pedidos.js`, `entregas.js`…) con una función que la dibuja y otra que la limpia al salir (por ejemplo, destruye el mapa). La navegación usa la dirección (`#pedidos`, `#entregas`), por lo que el botón "Atrás" del navegador funciona.

La página está pensada para personal con poca experiencia en tecnología (RNF-24):
- lenguaje sencillo, en español, con montos en colones y fechas de Costa Rica (RNF-25);
- mensajes de error que explican qué hacer, y confirmación antes de acciones importantes;
- un color fijo por sede, para que siempre se sepa en cuál se está trabajando;
- tablas que en el celular se convierten en tarjetas, y navegación por teclado.

### 17. La lógica y el orden de los datos quedan en el servidor
**Requerimiento:** RNF-06 y RNF-15.

El navegador **solo muestra** los datos: no calcula rutas, no decide si un pedido se acepta y no ordena listas. El historial de ventas, el ranking de productos y los peores pedidos llegan ya ordenados desde Java, con el MergeSort propio (decisión 7), y en el código de la página no se usa `sort()`. La página sí valida algunos datos antes de enviarlos (cantidades, campos vacíos) para avisar rápido, pero el servidor vuelve a validar todo, porque es el único que decide.

### 18. Mapa con Leaflet y OpenStreetMap
**Requerimiento:** RF-20 y RNF-21.

El recorrido de entregas se dibuja con **Leaflet 1.9.4**, una biblioteca gratuita de mapas, copiada dentro del proyecto para no depender de un servidor externo; el fondo del mapa usa los mapas libres de **OpenStreetMap**. Las coordenadas de cada lugar están en `ubicaciones.json` y se usan **solo para dibujar**: los tiempos y los caminos salen siempre del grafo y de Dijkstra. Las rutas se dibujan como líneas rectas entre lugares conectados, igual que en el grafo, y la zona aislada de Guanacaste se marca aparte. Si no hay internet, los puntos y las rutas se dibujan igual, solo sin el fondo del mapa.

### 19. Salida de entregas paso a paso en el servidor
**Requerimiento:** RF-13, RF-15, RF-16, RF-18 y RF-21.

`ControladorEntregas` guarda el estado de la salida en curso: la hora, las paradas hechas y las pendientes. Cada vez que se presiona **"Calcular siguiente punto de entrega"**:
1. pide la siguiente parada a `ServicioRutas`, que ejecuta Dijkstra desde la ubicación actual (decisión 3);
2. registra las ventas de esa parada con `ServicioEntregas` (decisión 6);
3. devuelve el estado actualizado, que la página dibuja en el mapa.

La **vista previa** del recorrido completo usa un planificador aparte, así que se puede consultar sin entregar nada ni interrumpir la salida en curso. Si al registrar una venta ocurre un error, la parada se muestra con un aviso en lugar de detener la salida.

### 20. Actualización periódica en lugar de conexión permanente
**Requerimiento:** RF-01 y RF-05.

Cuando otra sede cambia su stock, el cambio llega por RabbitMQ al backend (decisión 8). Para que la página lo muestre, las pantallas de **Inicio** e **Inventario** vuelven a pedir sus datos **cada 30 segundos**. Se eligió así, en lugar de una conexión permanente con el navegador (WebSocket), porque es más simple, no necesita bibliotecas nuevas y funciona con el servidor de un solo hilo. Para no gastar recursos:
- la pantalla solo se vuelve a dibujar si los datos cambiaron;
- no se pide nada mientras la pestaña del navegador está oculta;
- si una actualización falla, se conservan los últimos datos en lugar de mostrar un error.

Estas peticiones automáticas llevan el encabezado `X-ConviTEC-Automatica`, para que **no cuenten como actividad** y la sesión pueda cerrarse por inactividad (decisión 21). La pantalla **Pedidos** no se actualiza sola, para no cerrar el detalle que la persona está leyendo; tiene un botón **Actualizar**.

### 21. Acceso por sede con contraseñas cifradas
**Requerimiento:** RF-25, RF-26 y RNF-19.

El enunciado indica que cada sede accede solo a sus propios registros. Para que esto no dependa de la buena voluntad de quien abre la página, cada sede exige **inicio de sesión**, y **cada sede tiene sus propias cuentas**, guardadas en `datos/COD/acceso/cuentas.json`. Una cuenta de San José no sirve en Limón.

- **Contraseñas:** nunca se guardan. Se guarda una sal aleatoria y el resultado de PBKDF2-HMAC-SHA256 con 120 000 repeticiones (incluido en el JDK), lo que hace muy costoso adivinarlas aunque alguien copie el archivo. La comparación tarda lo mismo acierte o no, y si el usuario no existe se hace el mismo cálculo, para que el tiempo de respuesta no revele qué usuarios existen.
- **Primera cuenta y recuperación:** al arrancar sin cuentas, la sede muestra en su consola un **código de acceso** de un solo uso, que vence en 60 minutos y se anula tras 5 intentos incorrectos. El comando `codigo-acceso` genera otro para recuperar el acceso. Solo lo ve quien está frente a la computadora de la sede.
- **Cuentas:** desde la sección *Cuentas* se crean cuentas, se cambian contraseñas y se activan o desactivan, **solo de la propia sede** y siempre confirmando con la contraseña de quien hace el cambio. Nadie puede desactivar su propia cuenta, así la sede nunca queda sin acceso. No hay roles (decisión del grupo); un rol de administrador queda como mejora futura.
- **Sesiones:** se cierran tras **30 minutos sin uso** y a las 12 horas en cualquier caso. Tras 5 contraseñas incorrectas seguidas hay que esperar 30 segundos, y el doble en cada nuevo fallo, hasta 15 minutos.
- **Estructuras propias:** las cuentas y las sesiones se guardan en el árbol AVL del proyecto, sin colecciones de Java (RNF-03). Las sesiones viven solo en memoria: si la sede se reinicia, hay que volver a entrar.

### 22. Protección de la API
**Requerimiento:** RNF-17 y RNF-19.

Proteger solo las pantallas no basta, porque cualquiera podría llamar a la API directamente. Por eso `FiltroSesion` se pone delante de **todas** las rutas `/api/`, salvo las de iniciar sesión:
- **Sesión:** si la cookie no trae una sesión válida, responde 401, y la página muestra la pantalla de inicio de sesión. La cookie se llama distinto en cada sede (`convitec_SJO`, `convitec_LIM`…), porque el navegador comparte las cookies entre puertos de una misma computadora. Es `HttpOnly`, para que el JavaScript no pueda leerla, y `SameSite=Strict`, para que otros sitios no la envíen.
- **Origen de la petición:** toda petición que cambia algo (`POST`) debe traer el encabezado `X-ConviTEC: 1`, que agrega la página. Otra página web no puede agregarlo sin permiso del servidor, y así se impide que un sitio ajeno haga pedidos a nombre de quien tiene la sesión abierta.
- **Identificador de sesión:** es un valor aleatorio de 32 bytes, y en memoria se guarda solo su huella SHA-256, no el valor original.

### 23. Elección de sede y estado de las demás
**Requerimiento:** RNF-09, RNF-11 y RNF-24.

La pantalla de inicio de sesión muestra las cuatro sedes, y elegir otra abre su página. Para no enviar a nadie a una página que no carga, la pantalla revisa cada 8 segundos si el programa de cada sede responde en su puerto, y muestra en gris las que no están abiertas. La revisión solo pregunta si hay un programa escuchando: **no lee ningún dato** de la otra sede, por lo que se respeta que las sedes no accedan a la información de las demás (RNF-11). Como cada sede es un programa independiente (RNF-09), la revisión solo detecta las sedes **de la misma computadora**; las de la otra computadora aparecen como "No está abierta en esta computadora", y se usan desde su propia computadora.

## Cómo exportar los diagramas

Los diagramas están escritos en Mermaid. GitHub los muestra directamente al abrir los `.md`. Para pasarlos al documento final:

- **mermaid.live**: abrir https://mermaid.live, pegar el contenido de un bloque `mermaid` (sin las líneas con las comillas invertidas) y usar *Actions → PNG* o *SVG* para descargarlo.
- **VS Code**: instalar una extensión de vista previa de Mermaid, por ejemplo *Markdown Preview Mermaid Support*, y abrir la vista previa del `.md` (`Ctrl+Shift+V`, o `Cmd+Shift+V` en Mac). Desde la vista previa se puede copiar o capturar cada diagrama. Otra opción es la extensión *Mermaid Chart*, que también exporta a PNG y SVG.
