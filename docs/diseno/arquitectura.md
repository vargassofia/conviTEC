# Arquitectura

Parte del [DI3 — Diseño de la solución](DI3-diseno-solucion.md).

Convenciones de los diagramas:
- Los nombres de paquetes, clases, exchanges y colas son los del código (`src/main/java/cr/ac/tec/convitec`).
- Las figuras con forma de cilindro son archivos; las de forma hexagonal, el broker RabbitMQ.

## a) Componentes de una sede

Cada sede (LIB, ALA, SJO o LIM) es un proceso Java independiente con todos estos componentes. `app.Main` lee la configuración, arma la sede con `Sede.conInventarioReal` (que recupera el estado guardado en sus archivos) y abre la interfaz web y la consola.

```mermaid
flowchart TB
    empleado(["Dependiente de la sede"])

    subgraph presentacion["Presentación"]
        pagina["Página web<br/>HTML, CSS y JavaScript"]
        consola["app.ConsolaSede<br/>consola de la sede"]
    end

    subgraph webpkg["web y acceso"]
        servidor["web.ServidorWeb<br/>FiltroSesion, ManejadorApi"]
        controladores["Controladores<br/>Acceso, Inventario, Pedidos,<br/>Entregas, Estadísticas"]
        acceso["acceso.ServicioAcceso<br/>cuentas y sesiones"]
    end

    subgraph arranque["app y config"]
        main["app.Main<br/>ArgumentosSede"]
        sede["app.Sede<br/>conInventarioReal"]
        config["config.ConfigSede<br/>SedesConocidas"]
        props[("sedes/sede-COD.properties")]
    end

    subgraph servicios["Servicios de la sede"]
        spedidos["pedidos.ServicioPedidos<br/>implementa IGestorPedidos"]
        sinv["catalogo.ServicioInventario"]
        srutas["rutas.ServicioRutas<br/>implementa IServicioRutas"]
        sentregas["entregas.ServicioEntregas"]
        sestad["estadisticas.ServicioEstadisticas<br/>implementa IServicioEstadisticas"]
    end

    subgraph dominio["Lógica y estructuras"]
        catalogo["catalogo<br/>CatalogoGlobal, InventarioLocal<br/>(árbol AVL)"]
        grafo["grafo<br/>Grafo, Dijkstra, CargadorGrafo"]
        rutas["rutas<br/>PlanificadorEntregas, SalidasDiarias"]
        estad["estadisticas<br/>Ordenamiento (MergeSort)"]
        modelo["modelo<br/>Producto, Existencia, Pedido, Venta"]
        rutasjson[("rutas.json")]
    end

    subgraph persist["persistencia"]
        psede["PersistenciaSede<br/>AlmacenArchivos"]
        repventas["entregas.RepositorioVentasArchivo"]
        archivos[("datos/COD<br/>catalogo, inventario,<br/>pedidos, ventas, acceso")]
    end

    subgraph mensajeria["mensajeria"]
        mrabbit["MensajeriaRabbit<br/>implementa IMensajeria"]
        proc["ProcesadorMensajes"]
        pend["RespuestasPendientes"]
    end

    broker{{"Broker RabbitMQ"}}

    empleado --> pagina
    empleado --> consola
    pagina -->|"HTTP + JSON"| servidor
    servidor --> controladores
    controladores --> acceso
    acceso --> archivos

    main --> config
    config --> props
    main --> sede
    main --> servidor
    main --> consola
    consola --> sede

    controladores --> spedidos
    controladores --> sinv
    controladores --> srutas
    controladores --> sentregas
    controladores --> sestad

    spedidos --> catalogo
    spedidos --> mrabbit
    spedidos --> srutas
    sinv --> catalogo
    sinv --> mrabbit
    srutas --> rutas
    rutas --> grafo
    grafo --> rutasjson
    sentregas --> spedidos
    sentregas --> repventas
    sestad --> estad
    sestad --> repventas
    catalogo --> modelo
    estad --> modelo

    catalogo -.->|"avisa cambios (oyentes)"| psede
    spedidos -.->|"avisa cambios (oyentes)"| psede
    psede --> archivos
    repventas --> archivos

    mrabbit --> proc
    mrabbit --> pend
    proc --> catalogo
    mrabbit <-->|"AMQP 5672"| broker
```

Notas:
- `Sede.conInventarioReal` carga el catálogo, el inventario, los pedidos y las ventas desde `datos/COD` **antes** de conectar la mensajería, y repara los pedidos que quedaron a medias. Si los archivos no existen, usa el stock inicial del proyecto.
- Cada cambio en el inventario, el catálogo o los pedidos se guarda en cuanto ocurre (oyentes de cambios), y cada venta se guarda al registrarse.
- `app.Main` crea el `ServicioEntregas`, el `ServicioAcceso` y el `ServidorWeb` con los servicios de la sede.

## b) Despliegue en 2 computadoras

### Computadoras y procesos

Ejemplo probado: el broker y las sedes SJO y LIB en la computadora 1 (Windows); ALA y LIM en la computadora 2.

```mermaid
flowchart LR
    subgraph pc1["Computadora 1: Windows (broker)"]
        direction TB
        rabbit{{"RabbitMQ 4<br/>puerto 5672"}}
        sjo["Sede SJO<br/>java -jar convitec-sede.jar SJO<br/>HTTP 8083"]
        lib["Sede LIB<br/>java -jar convitec-sede.jar LIB<br/>HTTP 8081"]
        dsjo[("datos/SJO")]
        dlib[("datos/LIB")]
        sjo --- dsjo
        lib --- dlib
    end

    subgraph pc2["Computadora 2"]
        direction TB
        ala["Sede ALA<br/>--config sede-ALA.properties<br/>HTTP 8082"]
        lim["Sede LIM<br/>--config sede-LIM.properties<br/>HTTP 8084"]
        dala[("datos/ALA")]
        dlim[("datos/LIM")]
        ala --- dala
        lim --- dlim
    end

    sjo <-->|"AMQP localhost:5672<br/>usuario guest"| rabbit
    lib <-->|"AMQP localhost:5672<br/>usuario guest"| rabbit
    ala <-->|"AMQP IP-de-la-computadora-1:5672<br/>usuario convitec"| rabbit
    lim <-->|"AMQP IP-de-la-computadora-1:5672<br/>usuario convitec"| rabbit
```

- Cada sede usa solo sus archivos (`config.getCarpetaDatos()`), y no lee los de las otras.
- Las sedes de la computadora 2 usan un `.properties` externo (`--config`) con `rabbit.host` = IP de la computadora 1 y el usuario `convitec`. La clave puede ir en el archivo o en la variable de entorno `CONVITEC_RABBIT_CLAVE`.
- En la computadora 1 se crea el usuario `convitec` (el usuario `guest` solo funciona desde la misma computadora) y se abre el puerto 5672 en el firewall. Si el broker está en una Mac, además hay que comentar `NODE_IP_ADDRESS=127.0.0.1` en `rabbitmq-env.conf`. El paso a paso está en el [README](../../README.md#despliegue-en-2-computadoras).

### Topología de RabbitMQ

Definida en `mensajeria.TopologiaRabbit` y declarada por `MensajeriaRabbit.iniciar()`.

```mermaid
flowchart LR
    classDef exchange fill:#e3f0ff,stroke:#3b78c2
    classDef cola fill:#eef8ee,stroke:#3c8c3c

    pub["Sede que publica<br/>MensajeriaRabbit"]

    directo{"convitec.directo<br/>tipo direct"}:::exchange
    stock{"convitec.stock<br/>tipo fanout"}:::exchange

    qsLIB[["convitec.sede.LIB"]]:::cola
    qsALA[["convitec.sede.ALA"]]:::cola
    qsSJO[["convitec.sede.SJO"]]:::cola
    qsLIM[["convitec.sede.LIM"]]:::cola

    qkLIB[["convitec.stock.LIB"]]:::cola
    qkALA[["convitec.stock.ALA"]]:::cola
    qkSJO[["convitec.stock.SJO"]]:::cola
    qkLIM[["convitec.stock.LIM"]]:::cola

    resp[["amq.gen-... exclusiva<br/>respuestas de ALA"]]:::cola

    pub -->|"SOLICITAR_RESERVA<br/>CONFIRMAR_RESERVA<br/>LIBERAR_RESERVA"| directo
    pub -->|"ACTUALIZACION_STOCK"| stock
    pub -->|"RESPUESTA_RESERVA<br/>RESPUESTA_LIBERACION<br/>exchange por defecto, routing key = replyTo"| resp

    directo -->|"routing key LIB"| qsLIB
    directo -->|"routing key ALA"| qsALA
    directo -->|"routing key SJO"| qsSJO
    directo -->|"routing key LIM"| qsLIM

    stock --> qkLIB
    stock --> qkALA
    stock --> qkSJO
    stock --> qkLIM

    qsLIB --> cLIB["Sede LIB"]
    qkLIB --> cLIB
    qsALA --> cALA["Sede ALA"]
    qkALA --> cALA
    resp --> cALA
    qsSJO --> cSJO["Sede SJO"]
    qkSJO --> cSJO
    qsLIM --> cLIM["Sede LIM"]
    qkLIM --> cLIM
```

- Las colas `convitec.sede.COD` y `convitec.stock.COD` son **durables** (no exclusivas, sin autoDelete). Si una sede está apagada, sus mensajes la esperan.
- La cola de respuestas la crea el servidor (`queueDeclare()`). Es **exclusiva** y se borra sola cuando la sede se desconecta. Cada sede tiene la suya; en el diagrama solo se muestra la de ALA.
- La sede que publica en `convitec.stock` también recibe su propia copia en `convitec.stock.COD`, y `ProcesadorMensajes` la ignora.
- Cada sede debe correr **una sola vez**: si dos programas leen la misma cola, RabbitMQ les reparte los mensajes de forma alterna y cada uno recibe solo una parte.

## c) Paquetes y dependencias

Dependencias reales, obtenidas de los `import` de `src/main/java` (A → B significa "A usa clases de B"):

```mermaid
flowchart TB
    classDef ciclo stroke:#c0392b,stroke-width:2px

    app["app"]
    web["web"]
    acceso["acceso"]
    demo["demo"]
    pedidos["pedidos"]
    entregas["entregas"]
    persistencia["persistencia"]
    catalogo["catalogo"]:::ciclo
    estructuras["estructuras"]:::ciclo
    estadisticas["estadisticas"]:::ciclo
    rutas["rutas"]:::ciclo
    mensajeria["mensajeria"]:::ciclo
    servicios["servicios"]:::ciclo
    grafo["grafo"]
    modelo["modelo"]
    config["config"]

    app --> web
    app --> pedidos
    app --> entregas
    app --> persistencia
    app --> catalogo
    app --> acceso
    app --> demo
    app --> config

    web --> acceso
    web --> pedidos
    web --> entregas
    web --> catalogo
    web --> estadisticas
    web --> rutas

    acceso --> estructuras
    acceso --> persistencia
    pedidos --> catalogo
    pedidos --> mensajeria
    pedidos --> rutas
    pedidos --> modelo
    entregas --> persistencia
    entregas --> rutas
    entregas --> modelo
    persistencia --> catalogo
    persistencia --> modelo
    catalogo --> mensajeria
    catalogo --> modelo
    demo --> mensajeria
    estadisticas --> modelo
    mensajeria --> config
    rutas --> grafo
    servicios --> grafo
    servicios --> modelo

    catalogo <-->|"ciclo"| estructuras
    servicios <-->|"ciclo"| rutas
    servicios <-->|"ciclo"| estadisticas
    servicios <-->|"ciclo"| mensajeria
```

Para no recargar el diagrama, se omiten algunas flechas de `app` y `web` hacia paquetes que ya alcanzan por otro camino (`grafo`, `modelo`, `servicios`, `mensajeria`, `config`, `estadisticas` y `rutas`), y las de `catalogo`, `pedidos`, `entregas`, `estadisticas`, `rutas`, `mensajeria` y `demo` hacia `servicios`, cuyas interfaces implementan o usan.

Qué muestra:
- `grafo`, `modelo` y `config` no dependen de ningún otro paquete: son la base.
- `app` es el paquete que conoce a todos, porque es el que arma la sede. `web` usa los servicios de la sede, pero nunca accede a los archivos directamente.
- Los módulos de cada integrante se conectan por las interfaces de `servicios`. Por ejemplo, `entregas` solo conoce `IGestorPedidos` e `IRepositorioVentas`, y `mensajeria` solo conoce `IInventarioLocal` e `ICatalogoGlobal`.

**Ciclos que existen hoy (en rojo).** Hay 4 ciclos de dos paquetes:

| Ciclo | Causa |
|---|---|
| `servicios` ↔ `rutas` | `IServicioRutas` usa `rutas.SolicitudEntrega`, `rutas.ParadaEntrega` y `rutas.RecorridoEntrega` |
| `servicios` ↔ `estadisticas` | `IServicioEstadisticas` usa `estadisticas.ProductoEstrella` y `estadisticas.ResumenProducto` |
| `servicios` ↔ `mensajeria` | `IMensajeria` e `IInventarioLocal` usan `mensajeria.RespuestaReserva` |
| `catalogo` ↔ `estructuras` | `estructuras.ArbolAVL` hereda de `catalogo.AVLTree`, y a la vez `CatalogoGlobal` e `InventarioLocal` usan `ArbolAVL` |

Estos ciclos no impiden compilar ni probar el proyecto, pero hacen que esos paquetes no se puedan separar. **Mejoras propuestas** (no aplicadas):
- mover las clases de resultado, que son inmutables y no tienen lógica, a `modelo`, para que `servicios` dependa solo de `modelo` y `grafo`;
- mover la implementación del árbol AVL a `estructuras`, para que `catalogo` dependa de `estructuras` y no al revés.
