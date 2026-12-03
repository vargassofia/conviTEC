# UML de clases de ConviTEC

Estos diagramas reflejan las clases de `src/main/java` del repositorio actual y priorizan el flujo de producción de una sede (`Main` crea `Sede.conInventarioReal`). No se dibujan dependencias UML hacia `java.util` ni bibliotecas externas; se conservan tipos del JDK cuando aparecen en firmas relevantes. El paquete `demo` se excluye del dibujo porque solo se usa en pruebas. La interfaz web, la API REST y el control de acceso están en la sección 9.

## 1. Vista general

```mermaid
classDiagram
    class Main
    class Sede
    class ConfigSede
    class ServidorWeb
    class ServicioAcceso
    class CatalogoGlobal
    class InventarioLocal
    class ServicioInventario
    class ServicioPedidos
    class ServicioRutas
    class ServicioEntregas
    class ServicioEstadisticas
    class RepositorioVentasArchivo
    class PersistenciaSede
    class Grafo
    class Producto
    class Pedido
    class DetallePedido
    class Venta
    class DetalleVenta
    class Existencia
    class EstadoPedido {
        <<enumeration>>
    }
    class ArbolAVL
    class AlmacenArchivos
    class Ordenamiento
    class MinHeap
    class RespuestasPendientes
    class MensajeriaRabbit
    class ProcesadorMensajes
    class IInventarioLocal {
        <<interface>>
    }
    class ICatalogoGlobal {
        <<interface>>
    }
    class IGestorPedidos {
        <<interface>>
    }
    class IRepositorioVentas {
        <<interface>>
    }
    class IServicioRutas {
        <<interface>>
    }
    class IServicioEstadisticas {
        <<interface>>
    }
    class IMensajeria {
        <<interface>>
    }
    class IMensajeriaLiberaciones {
        <<interface>>
    }

    Main ..> Sede : conInventarioReal
    Main ..> ConfigSede
    Sede --> "1" ConfigSede : config
    Sede --> ServicioRutas : servicioRutas
    Sede --> ServicioEstadisticas : estadisticas
    Sede --> ServicioInventario : servicioInventario
    Sede --> ServicioPedidos : servicioPedidos
    Sede --> IMensajeria : mensajeria
    Sede --> IInventarioLocal : inventario
    Sede --> ICatalogoGlobal : catalogo
    Sede --> IRepositorioVentas : repositorioVentas
    Sede --> PersistenciaSede : persistencia local

    CatalogoGlobal ..|> ICatalogoGlobal
    InventarioLocal ..|> IInventarioLocal
    ServicioPedidos ..|> IGestorPedidos
    ServicioRutas ..|> IServicioRutas
    ServicioEstadisticas ..|> IServicioEstadisticas
    RepositorioVentasArchivo ..|> IRepositorioVentas
    MensajeriaRabbit ..|> IMensajeria
    MensajeriaRabbit ..|> IMensajeriaLiberaciones

    ServicioInventario --> InventarioLocal
    ServicioInventario --> CatalogoGlobal
    ServicioInventario --> IMensajeria
    ServicioPedidos --> InventarioLocal
    ServicioPedidos --> CatalogoGlobal
    ServicioPedidos --> IMensajeria
    ServicioPedidos --> IServicioRutas
    ServicioPedidos ..> IMensajeriaLiberaciones : capacidad opcional
    ServicioEntregas --> IGestorPedidos
    ServicioEntregas --> IRepositorioVentas
    ServicioEntregas ..> Venta : registra
    ServicioEstadisticas --> IRepositorioVentas
    ServicioRutas --> Grafo
    MensajeriaRabbit *-- ProcesadorMensajes
    ProcesadorMensajes --> IInventarioLocal
    ProcesadorMensajes --> ICatalogoGlobal
    Pedido "1" *-- "0..*" DetallePedido : detalles
    Pedido --> "1" EstadoPedido : estado
    Venta "1" *-- "1..*" DetalleVenta : detalles
    CatalogoGlobal ..> Producto : indexa
    InventarioLocal ..> Existencia : indexa
    CatalogoGlobal *-- "2" ArbolAVL : índices
    InventarioLocal *-- "2" ArbolAVL : índices
    PersistenciaSede --> AlmacenArchivos
    ServicioEstadisticas ..> Ordenamiento
    MensajeriaRabbit *-- RespuestasPendientes
    Main ..> ServidorWeb : crea e inicia
    Main ..> ServicioAcceso : crea
    ServidorWeb ..> ServicioPedidos : usa
    ServidorWeb ..> ServicioInventario : usa
    ServidorWeb ..> ServicioRutas : usa
    ServidorWeb ..> ServicioEntregas : usa
    ServidorWeb ..> ServicioEstadisticas : usa
    ServidorWeb ..> ServicioAcceso : usa
```

La asociación de una sede con `PersistenciaSede` apunta a su carpeta configurada; no implica acceso a los archivos de otra sede. El catálogo replica por mensajería las últimas existencias conocidas, no lee los almacenes de otras sedes.

## 2. Modelo de dominio

```mermaid
classDiagram
    class Producto {
        -String codigo
        -String nombre
        -String descripcion
        -String categoria
        -double precio
        +Producto(String codigo, String nombre, String descripcion, String categoria, double precio)
        +conPrecio(double nuevoPrecio) Producto
        +compararPorCodigo(Producto otro) int
    }
    class Existencia {
        -String codigoProducto
        -int cantidadDisponible
        -int cantidadReservada
        +Existencia(String codigoProducto, int cantidadDisponible)
        +Existencia(String codigoProducto, int cantidadDisponible, int cantidadReservada)
        +reservar(int cantidad) boolean
        +liberar(int cantidad) void
        +confirmar(int cantidad) void
        +agregar(int cantidad) void
        +descontar(int cantidad) void
        +getTotal() int
        +copia() Existencia
    }
    class Pedido {
        -String id
        -String sedeOrigen
        -String destino
        -LocalDateTime fechaCreacion
        -EstadoPedido estado
        -String motivoCancelacion
        -DetallePedido[] detalles
        -String[] sedesParticipantes
        -LocalDateTime fechaEntrega
        +Pedido(String id, String sedeOrigen, String destino, LocalDateTime fechaCreacion, EstadoPedido estado, String motivoCancelacion, DetallePedido[] detalles, String[] sedesParticipantes)
        +actualizarProgreso(DetallePedido[] nuevosDetalles, String[] nuevasSedes) void
        +getMontoTotal() double
        +confirmar() void
        +cancelar(String motivo) void
        +marcarEntregado(LocalDateTime fechaHora) void
        +copia() Pedido
    }
    class DetallePedido {
        -String codigoProducto
        -String nombre
        -int cantidad
        -double precioUnitario
        -String sedeSurtidora
        +DetallePedido(String codigoProducto, String nombre, int cantidad, double precioUnitario, String sedeSurtidora)
        +getSubtotal() double
    }
    class EstadoPedido {
        <<enumeration>>
        EN_PROCESO
        CONFIRMADO
        CANCELADO
        ENTREGADO
    }
    class Venta {
        -String idVenta
        -String idPedido
        -String sede
        -String destino
        -LocalDateTime fechaHora
        -String horaSalida
        -DetalleVenta[] detalles
        -double montoTotal
        -int tiempoTraslado
        +Venta(String idVenta, String idPedido, String sede, String destino, LocalDateTime fechaHora, String horaSalida, DetalleVenta[] detalles, int tiempoTraslado)
        +getDetalles() DetalleVenta[]
        +getMontoTotal() double
        +getTiempoTraslado() int
        +getRendimiento() double
    }
    class DetalleVenta {
        -String codigoProducto
        -String nombreProducto
        -int cantidad
        -double precioUnitario
        -double subtotal
        +DetalleVenta(String codigoProducto, String nombreProducto, int cantidad, double precioUnitario)
        +getSubtotal() double
    }

    Pedido "1" *-- "0..*" DetallePedido : detalles
    Pedido --> "1" EstadoPedido : estado
    Venta "1" *-- "1..*" DetalleVenta : detalles
```

`Pedido` permite arreglos de detalles vacíos durante estados iniciales/cancelados; por eso la multiplicidad general es `0..*`. `Venta` valida al menos un detalle. Los detalles guardan el código y los datos del producto como valores, no una referencia a `Producto`.

## 3. Estructuras propias

```mermaid
classDiagram
    class ArbolAVL {
    }
    class AVLTree {
        -Nodo raiz
        -int cantidad
        +insertar(K clave, V valor) boolean
        +actualizar(K clave, V valor) boolean
        +buscar(K clave) V
        +eliminar(K clave) boolean
        +tamano() int
        +recorrerEnOrden(Visitante visitante) void
        +valoresEnOrden() Object[]
        +clavesEnOrden() Object[]
    }
    class Visitante {
        <<interface>>
        +visitar(K clave, V valor) void
    }
    class Nodo {
        -K clave
        -V valor
        -int altura
        -Nodo izquierdo
        -Nodo derecho
    }
    class MinHeap {
        -Object[] elementos
        -int tamano
        +insertar(T elemento) void
        +verMinimo() T
        +extraerMinimo() T
        +estaVacio() boolean
        +getTamano() int
    }
    class CatalogoGlobal
    class InventarioLocal
    class ServicioAcceso
    class ServicioPedidos
    class Pedido
    class NodoPendiente {
        -Pedido pedido
        -NodoPendiente siguiente
    }

    ArbolAVL --|> AVLTree
    AVLTree "1" *-- "0..*" Nodo : nodos privados
    Nodo "1" *-- "0..2" Nodo : izquierdo / derecho
    AVLTree ..> Visitante : recorre en orden
    CatalogoGlobal "1" *-- "2" ArbolAVL : productos y stocks
    InventarioLocal "1" *-- "2" ArbolAVL : existencias y reservas
    ServicioAcceso "1" *-- "3" ArbolAVL : cuentas, sesiones e intentos
    ServicioPedidos "1" *-- "0..*" NodoPendiente : primeroPendiente
    NodoPendiente --> Pedido : pedido
```

`ArbolAVL<K,V>` es un subtipo vacío de `catalogo.AVLTree<K,V>`; el nodo privado está declarado en `AVLTree`, no en `ArbolAVL`. Los parámetros genéricos se expresan en esta nota para mantener compatibilidad con los parsers Mermaid de IntelliJ. `CatalogoGlobal` instancia `ArbolAVL<String, Producto>` y `ArbolAVL<String, Integer>`; `InventarioLocal` instancia `ArbolAVL<String, Existencia>` y `ArbolAVL<String, Integer>`. `MinHeap<T>` recibe un `Comparator<? super T>` en su constructor, pero no se dibuja ese tipo de biblioteca ni existe una clase `Criterio` del proyecto. `Dijkstra` implementa su búsqueda con arreglos y no usa `MinHeap`. `ServicioPedidos` mantiene sus pedidos pendientes mediante una cadena privada de `NodoPendiente`; no hay una clase reutilizable `ListaEnlazada` ni `Cola`.

## 4. Catálogo, inventario y pedidos

```mermaid
classDiagram
    class CatalogoGlobal {
        -ArbolAVL productos
        -ArbolAVL existenciasConocidas
        -OyenteCambiosCatalogo oyenteCambios
        +registrarProducto(Producto producto) void
        +actualizarStock(String codigoSede, String codigoProducto, int cantidadNueva) void
        +disponibilidadDe(String codigoProducto) DisponibilidadSede[]
        +listarCatalogo() ProductoCatalogo[]
        +obtenerProducto(String codigoProducto) Producto
        +exportarProductos() Producto[]
        +exportarStocksConocidos() StockConocido[]
    }
    class InventarioLocal {
        -CatalogoGlobal catalogo
        -ArbolAVL existencias
        -ArbolAVL reservas
        -OyenteCambiosInventario oyenteCambios
        +reservar(String idPedido, String codigoProducto, int cantidad) RespuestaReserva
        +confirmar(String idPedido, String codigoProducto) int
        +liberar(String idPedido, String codigoProducto) void
        +agregarUnidades(String codigoProducto, int cantidad) int
        +descontar(String codigoProducto, int cantidad) int
        +consultar(String codigoProducto) ExistenciaInventario
        +listarExistencias() ExistenciaInventario[]
    }
    class ServicioInventario {
        -InventarioLocal inventario
        -CatalogoGlobal catalogo
        -IMensajeria mensajeria
        +consultarInventarioLocal() ExistenciaInventario[]
        +consultarCatalogoGlobal() ProductoCatalogo[]
        +agregarUnidades(String codigoProducto, int cantidad) int
        +descontar(String codigoProducto, int cantidad) int
    }
    class ServicioPedidos {
        -String nombreSede
        -String codigoSede
        -InventarioLocal inventario
        -CatalogoGlobal catalogo
        -IMensajeria mensajeria
        -IServicioRutas servicioRutas
        -NodoPendiente primeroPendiente
        -OyenteCambiosPedidos oyenteCambios
        -OyenteLiberacionesPendientes oyenteLiberaciones
        +registrarPedido(String destino, SolicitudLinea[] lineas) ResultadoPedido
        +listarPendientes() Pedido[]
        +listarHistorial() Pedido[]
        +buscarPorId(String idPedido) Pedido
        +construirSolicitudesEntrega() SolicitudEntrega[]
        +obtenerDetalle(String idPedido) DetalleVenta[]
        +marcarEntregado(String idPedido, LocalDateTime fechaHora) void
        +recuperarPedidosIncompletos() int
    }
    class NodoPendiente {
        -Pedido pedido
        -NodoPendiente siguiente
    }
    class IInventarioLocal {
        <<interface>>
        +reservar(String idPedido, String codigoProducto, int cantidad) RespuestaReserva
        +confirmar(String idPedido, String codigoProducto) int
        +liberar(String idPedido, String codigoProducto) void
    }
    class ICatalogoGlobal {
        <<interface>>
        +actualizarStock(String codigoSede, String codigoProducto, int cantidadNueva) void
    }
    class IGestorPedidos {
        <<interface>>
        +obtenerDetalle(String idPedido) DetalleVenta[]
        +marcarEntregado(String idPedido, LocalDateTime fechaHora) void
    }
    class IMensajeriaLiberaciones {
        <<interface>>
        +enviarLiberacion(String sedeDestino, String idPedido, String codigoProducto, String idOperacion) void
        +establecerOyenteConfirmacionLiberacion(OyenteConfirmacionLiberacion oyente) void
    }
    class ExistenciaInventario {
        -String codigoProducto
        -String nombreProducto
        -double precio
        -int cantidadDisponible
        -int cantidadReservada
    }
    class ProductoCatalogo {
        -Producto producto
        -DisponibilidadSede[] disponibilidades
    }
    class DisponibilidadSede {
        -String codigoSede
        -int cantidadDisponible
    }
    class StockConocido {
        -String codigoSede
        -String codigoProducto
        -int cantidad
    }
    class ReservaPersistida {
        -String idPedido
        -String codigoProducto
        -int cantidad
    }
    class SolicitudLinea {
        -String codigoProducto
        -int cantidad
        +SolicitudLinea(String codigoProducto, int cantidad)
    }
    class ResultadoPedido {
        -boolean aceptado
        -Pedido pedido
        -String motivo
    }
    class IMensajeria {
        <<interface>>
    }
    class IServicioRutas {
        <<interface>>
    }
    class Producto
    class Existencia
    class Pedido
    class DetallePedido
    class DetalleVenta
    class SolicitudEntrega

    CatalogoGlobal ..|> ICatalogoGlobal
    InventarioLocal ..|> IInventarioLocal
    ServicioPedidos ..|> IGestorPedidos
    CatalogoGlobal --> Producto : índice
    CatalogoGlobal ..> ProductoCatalogo : produce
    CatalogoGlobal ..> DisponibilidadSede : consulta
    CatalogoGlobal ..> StockConocido : exporta
    InventarioLocal --> CatalogoGlobal : catálogo local
    InventarioLocal --> Existencia : árbol local
    InventarioLocal ..> ReservaPersistida : exporta
    InventarioLocal ..> ExistenciaInventario : produce
    ProductoCatalogo --> Producto : producto
    ProductoCatalogo --> "0..*" DisponibilidadSede : disponibilidades
    ResultadoPedido --> Pedido : pedido
    ServicioInventario --> InventarioLocal
    ServicioInventario --> CatalogoGlobal
    ServicioInventario --> IMensajeria
    ServicioPedidos --> InventarioLocal
    ServicioPedidos --> CatalogoGlobal
    ServicioPedidos --> IMensajeria
    ServicioPedidos ..> IMensajeriaLiberaciones : capacidad opcional
    ServicioPedidos --> IServicioRutas
    ServicioPedidos ..> SolicitudLinea : recibe
    ServicioPedidos ..> Pedido : crea y gestiona
    ServicioPedidos ..> DetallePedido : asigna unidades
    ServicioPedidos ..> DetalleVenta : adapta para entregas
    ServicioPedidos ..> SolicitudEntrega : prepara rutas
    ServicioPedidos ..> ResultadoPedido : devuelve
    ServicioPedidos *-- "0..*" NodoPendiente : pendientes
    NodoPendiente --> Pedido : pedido
```

`ServicioPedidos` implementa `IGestorPedidos`, pero sus dependencias de inventario y catálogo son las clases concretas `InventarioLocal` y `CatalogoGlobal`. Las estructuras de salida de catálogo e inventario son DTOs del paquete `catalogo`.

## 5. Persistencia

```mermaid
classDiagram
    class PersistenciaSede {
        -AlmacenArchivos almacen
        +PersistenciaSede(String carpeta)
        +cargarCatalogo() CatalogoCargado
        +cargarInventario() InventarioCargado
        +cargarInventario(Producto[] productosCatalogo) InventarioCargado
        +cargarPedidos() PedidosCargados
        +guardarCatalogo(Producto[] productos, StockConocido[] stocks) void
        +guardarInventario(Existencia[] existencias, ReservaPersistida[] reservas) void
        +guardarPedidos(Pedido[] pedidos, int consecutivo) void
        +registrarLiberacionPendiente(LiberacionPendiente pendiente) void
        +cargarLiberacionesPendientes() LiberacionPendiente[]
        +confirmarLiberacionPendiente(String idOperacion) void
        +limpiarLiberacionesDelPedido(String idPedido) void
        +getAlmacen() AlmacenArchivos
    }
    class AlmacenArchivos {
        -Path carpeta
        +getCarpeta() Path
        +cargar(String nombre, Class tipo, T vacio, Predicate validador) ResultadoCarga
        +guardar(String nombre, Object valor) void
    }
    class ResultadoCarga {
        -T valor
        -boolean existia
        -boolean valido
        +getValor() T
        +existia() boolean
        +esValido() boolean
    }
    class LiberacionPendiente {
        -String idOperacion
        -String idPedido
        -String sedeDestino
        -String codigoProducto
    }
    class CatalogoCargado {
        -Producto[] productos
        -StockConocido[] stocks
        -boolean existia
        -boolean valido
        +getProductos() Producto[]
        +getStocks() StockConocido[]
    }
    class InventarioCargado {
        -Existencia[] existencias
        -ReservaPersistida[] reservas
        -boolean existia
        -boolean valido
        +getExistencias() Existencia[]
        +getReservas() ReservaPersistida[]
    }
    class PedidosCargados {
        -Pedido[] pedidos
        -int consecutivo
        -boolean existia
        -boolean valido
        +getPedidos() Pedido[]
        +getConsecutivo() int
    }
    class RepositorioVentasArchivo {
        -AlmacenArchivos almacen
        -Venta[] ventas
        +RepositorioVentasArchivo(PersistenciaSede persistencia)
        +guardar(Venta venta) void
        +listar() Venta[]
        +buscarPorIdPedido(String idPedido) Venta
    }
    class IRepositorioVentas {
        <<interface>>
    }
    class OyenteCambiosCatalogo {
        <<interface>>
        +alCambiar(Producto[] productos, StockConocido[] stocks) void
    }
    class OyenteCambiosInventario {
        <<interface>>
        +alCambiar(Existencia[] existencias, ReservaPersistida[] reservas) void
    }
    class OyenteCambiosPedidos {
        <<interface>>
        +alCambiar(Pedido[] pedidos, int consecutivo) void
    }
    class OyenteLiberacionesPendientes {
        <<interface>>
        +registrar(String idOperacion, String idPedido, String sedeDestino, String codigoProducto) void
        +limpiarPedido(String idPedido) void
    }
    class CatalogoGlobal
    class InventarioLocal
    class ServicioPedidos
    class ArchivoCatalogo
    class ArchivoInventario
    class ArchivoPedidos
    class ArchivoLiberaciones
    class RegistroProductoInterno
    class RegistroStockInterno
    class RegistroExistenciaInterno
    class RegistroReservaInterno
    class RegistroPedidoInterno
    class RegistroDetallePedidoInterno
    class RegistroLiberacionInterno
    class ArchivoVentas
    class RegistroVentaInterno
    class RegistroDetalleVentaInterno
    class RegistroProducto {
        +String codigo
        +String nombre
        +String descripcion
        +String categoria
        +double precio
        +desdeModelo(Producto producto)$ RegistroProducto
        +haciaModelo() Producto
    }
    class RegistroExistencia {
        +String codigo
        +int disponible
        +int reservado
        +desdeModelo(Existencia existencia)$ RegistroExistencia
        +haciaModelo() Existencia
    }
    class RegistroReserva {
        +String idPedido
        +String codigo
        +int cantidad
        +desdeModelo(ReservaPersistida reserva)$ RegistroReserva
        +haciaModelo() ReservaPersistida
    }
    class RegistroPedido {
        +String id
        +String sedeOrigen
        +String destino
        +String fechaCreacion
        +String estado
        +String motivoCancelacion
        +RegistroDetallePedido[] detalles
        +String[] sedesParticipantes
        +String fechaEntrega
        +desdeModelo(Pedido pedido)$ RegistroPedido
        +haciaModelo() Pedido
    }
    class RegistroDetallePedido {
        +String codigo
        +String nombre
        +int cantidad
        +double precioUnitario
        +String sedeSurtidora
        +desdeModelo(DetallePedido detalle)$ RegistroDetallePedido
        +haciaModelo() DetallePedido
    }
    class RegistroStockConocido {
        +String codigoSede
        +String codigoProducto
        +int stock
        +desdeModelo(String sede, String codigo, int stock)$ RegistroStockConocido
        +haciaModelo() DisponibilidadSede
    }
    class RegistroVenta {
        +String idVenta
        +String idPedido
        +String sede
        +String destino
        +String fechaHora
        +String horaSalida
        +RegistroDetalleVenta[] detalles
        +int tiempoTraslado
        +desdeModelo(Venta venta)$ RegistroVenta
        +haciaModelo() Venta
    }
    class RegistroDetalleVenta {
        +String codigo
        +String nombre
        +int cantidad
        +double precioUnitario
        +desdeModelo(DetalleVenta detalle)$ RegistroDetalleVenta
        +haciaModelo() DetalleVenta
    }

    PersistenciaSede *-- "1" AlmacenArchivos : almacen
    RepositorioVentasArchivo --> AlmacenArchivos : reutiliza el almacén
    RepositorioVentasArchivo ..|> IRepositorioVentas
    AlmacenArchivos ..> ResultadoCarga : devuelve al cargar
    PersistenciaSede ..> CatalogoCargado : devuelve
    PersistenciaSede ..> InventarioCargado : devuelve
    PersistenciaSede ..> PedidosCargados : devuelve
    PersistenciaSede ..> LiberacionPendiente : guarda y restaura
    CatalogoGlobal --> OyenteCambiosCatalogo : notifica
    InventarioLocal --> OyenteCambiosInventario : notifica
    ServicioPedidos --> OyenteCambiosPedidos : notifica
    ServicioPedidos --> OyenteLiberacionesPendientes : registra liberaciones
    PersistenciaSede ..> OyenteCambiosCatalogo : Sede conecta guardarCatalogo
    PersistenciaSede ..> OyenteCambiosInventario : Sede conecta guardarInventario
    PersistenciaSede ..> OyenteCambiosPedidos : Sede conecta guardarPedidos
    PersistenciaSede ..> ArchivoCatalogo : archivo lógico
    PersistenciaSede ..> ArchivoInventario : archivo lógico
    PersistenciaSede ..> ArchivoPedidos : archivo lógico
    PersistenciaSede ..> ArchivoLiberaciones : archivo lógico
    ArchivoCatalogo *-- "0..*" RegistroProductoInterno : productos
    ArchivoCatalogo *-- "0..*" RegistroStockInterno : stocks
    ArchivoInventario *-- "0..*" RegistroExistenciaInterno : existencias
    ArchivoInventario *-- "0..*" RegistroReservaInterno : reservas
    ArchivoPedidos *-- "0..*" RegistroPedidoInterno : pedidos
    RegistroPedidoInterno *-- "0..*" RegistroDetallePedidoInterno : detalles
    ArchivoLiberaciones *-- "0..*" RegistroLiberacionInterno : liberaciones
    RepositorioVentasArchivo ..> ArchivoVentas : archivo lógico
    ArchivoVentas *-- "0..*" RegistroVentaInterno : ventas
    RegistroVentaInterno *-- "1..*" RegistroDetalleVentaInterno : detalles
    RegistroProducto ..> Producto : convierte
    RegistroExistencia ..> Existencia : convierte
    RegistroReserva ..> ReservaPersistida : convierte
    RegistroPedido *-- "0..*" RegistroDetallePedido : detalles
    RegistroPedido ..> Pedido : convierte
    RegistroDetallePedido ..> DetallePedido : convierte
    RegistroStockConocido ..> DisponibilidadSede : convierte
    RegistroVenta *-- "1..*" RegistroDetalleVenta : detalles
    RegistroVenta ..> Venta : convierte
    RegistroDetalleVenta ..> DetalleVenta : convierte
```

`ArchivoCatalogo`, `ArchivoInventario`, `ArchivoPedidos`, `ArchivoLiberaciones` y los registros con sufijo `Interno` representan DTOs privados anidados que usa la persistencia activa; los nombres calificados reales son `PersistenciaSede.ArchivoCatalogo`, `PersistenciaSede.RegistroProducto`, etc. Se usan nombres simples en el bloque Mermaid para compatibilidad con parsers que no admiten alias entre comillas. Las clases públicas `persistencia.RegistroProducto`, `RegistroExistencia`, `RegistroReserva`, `RegistroPedido`, `RegistroDetallePedido`, `RegistroStockConocido`, `RegistroVenta` y `RegistroDetalleVenta` también existen y ofrecen conversiones `desdeModelo`/`haciaModelo`, pero la persistencia actual define copias privadas anidadas en `PersistenciaSede` y `RepositorioVentasArchivo`; no se conectan a esas clases públicas. La carga y la recuperación del estado las hacen `PersistenciaSede`, `Sede.conInventarioReal` y `ServicioPedidos`.

Las firmas genéricas reales que se abrevian en el diagrama son `AlmacenArchivos.cargar<T>(String, Class<T>, T, Predicate<T>): ResultadoCarga<T>` y `ResultadoCarga<T>`. La sintaxis de parámetros genéricos se deja fuera del bloque Mermaid para evitar errores de análisis en IntelliJ.

## 6. Contratos entre módulos

```mermaid
classDiagram
    class IInventarioLocal {
        <<interface>>
        +reservar(String idPedido, String codigoProducto, int cantidad) RespuestaReserva
        +confirmar(String idPedido, String codigoProducto) int
        +liberar(String idPedido, String codigoProducto) void
    }
    class ICatalogoGlobal {
        <<interface>>
        +actualizarStock(String codigoSede, String codigoProducto, int cantidadNueva) void
    }
    class IGestorPedidos {
        <<interface>>
        +obtenerDetalle(String idPedido) DetalleVenta[]
        +marcarEntregado(String idPedido, LocalDateTime fechaHora) void
    }
    class IRepositorioVentas {
        <<interface>>
        +guardar(Venta venta) void
        +listar() Venta[]
        +buscarPorIdPedido(String idPedido) Venta
    }
    class IServicioRutas {
        <<interface>>
        +existeRuta(String origen, String destino) boolean
        +caminoMasCorto(String origen, String destino) ResultadoRuta
        +iniciarRecorrido(SolicitudEntrega[] pendientes, String horaSalida) void
        +hayEntregasPendientes() boolean
        +calcularSiguienteEntrega() ParadaEntrega
        +obtenerRecorrido() RecorridoEntrega
        +planificarRecorridoCompleto(SolicitudEntrega[] pendientes, String horaSalida) RecorridoEntrega
    }
    class IServicioEstadisticas {
        <<interface>>
        +historialVentas() Venta[]
        +historialVentas(LocalDate desde, LocalDate hasta) Venta[]
        +productoEstrella() ProductoEstrella
        +rankingProductos() ResumenProducto[]
        +peoresPedidos(int cantidad) Venta[]
        +montoTotalVendido() double
    }
    class IMensajeria {
        <<interface>>
        +iniciar() void
        +cerrar() void
        +solicitarReserva(String sedeDestino, String idPedido, String codigoProducto, int cantidad) RespuestaReserva
        +confirmarReserva(String sedeDestino, String idPedido, String codigoProducto) void
        +liberarReserva(String sedeDestino, String idPedido, String codigoProducto) void
        +publicarActualizacionStock(String codigoProducto, int cantidadNueva) void
    }
    class IMensajeriaLiberaciones {
        <<interface>>
        +enviarLiberacion(String sedeDestino, String idPedido, String codigoProducto, String idOperacion) void
        +establecerOyenteConfirmacionLiberacion(OyenteConfirmacionLiberacion oyente) void
    }
    class InventarioLocal
    class CatalogoGlobal
    class ServicioPedidos
    class RepositorioVentasArchivo
    class RepositorioVentasMemoria
    class ServicioRutas
    class ServicioEstadisticas
    class MensajeriaRabbit

    InventarioLocal ..|> IInventarioLocal
    CatalogoGlobal ..|> ICatalogoGlobal
    ServicioPedidos ..|> IGestorPedidos
    RepositorioVentasArchivo ..|> IRepositorioVentas
    RepositorioVentasMemoria ..|> IRepositorioVentas
    ServicioRutas ..|> IServicioRutas
    ServicioEstadisticas ..|> IServicioEstadisticas
    MensajeriaRabbit ..|> IMensajeria
    MensajeriaRabbit ..|> IMensajeriaLiberaciones
```

Todas las interfaces solicitadas tienen implementador en el código de producción. `RepositorioVentasMemoria` también implementa el contrato, pero queda en la fábrica de compatibilidad `Sede.conDemostracion`; el arranque real usa `RepositorioVentasArchivo`. `IMensajeriaLiberaciones` es un contrato adicional que usa el flujo reintentable de liberación.

## 7. Grafo, rutas y estadísticas

```mermaid
classDiagram
    class Grafo {
        +int SIN_CONEXION$
        -String[] nombres
        -String[] claves
        -int[][] matriz
        -String[][] idsRuta
        -int cantidadVertices
        -int cantidadAristas
        +agregarVertice(String nombre) int
        +indiceDe(String nombre) int
        +indiceObligatorio(String nombre) int
        +agregarArista(String origen, String destino, int tiempo, String idRuta) void
        +getPeso(int i, int j) int
        +sonAdyacentes(int i, int j) boolean
        +getIdRuta(int i, int j) String
    }
    class Dijkstra {
        <<utility>>
        +calcular(Grafo grafo, int origen)$ ResultadoDijkstra
        +calcular(Grafo grafo, String origen)$ ResultadoDijkstra
        +caminoMasCorto(Grafo grafo, String origen, String destino)$ ResultadoRuta
        +existeRuta(Grafo grafo, String origen, String destino)$ boolean
    }
    class ResultadoDijkstra {
        -Grafo grafo
        -int origen
        -int[] distancias
        -int[] previos
        +getDistancia(int destino) int
        +esAlcanzable(int destino) boolean
        +getCamino(int destino) String[]
    }
    class ResultadoRuta {
        -String origen
        -String destino
        -int tiempoTotal
        -String[] camino
        -boolean alcanzable
        +getTiempoTotal() int
        +getCamino() String[]
        +esAlcanzable() boolean
    }
    class CargadorGrafo {
        <<utility>>
        +cargarDesdeArchivo(Path archivo)$ Grafo
        +cargarDesdeRecurso(String nombreRecurso)$ Grafo
        +cargarDesdeTexto(String json)$ Grafo
    }
    class IServicioRutas {
        <<interface>>
    }
    class ServicioRutas {
        -Grafo grafo
        -PlanificadorEntregas planificador
        +ServicioRutas(Grafo grafo, String sede)
        +existeRuta(String origen, String destino) boolean
        +caminoMasCorto(String origen, String destino) ResultadoRuta
        +iniciarRecorrido(SolicitudEntrega[] pendientes, String horaSalida) void
        +calcularSiguienteEntrega() ParadaEntrega
        +obtenerRecorrido() RecorridoEntrega
        +planificarRecorridoCompleto(SolicitudEntrega[] pendientes, String horaSalida) RecorridoEntrega
    }
    class PlanificadorEntregas {
        -Grafo grafo
        -int indiceSede
        -int ubicacionActual
        -int tiempoAcumulado
        -ResultadoDijkstra distanciasDesdeActual
        -ParadaEntrega[] paradas
        +iniciarRecorrido(SolicitudEntrega[] pendientes, String horaSalida) void
        +hayEntregasPendientes() boolean
        +calcularSiguienteEntrega() ParadaEntrega
        +obtenerRecorrido() RecorridoEntrega
        +planificarRecorridoCompleto(SolicitudEntrega[] pendientes, String horaSalida) RecorridoEntrega
    }
    class SolicitudEntrega {
        -String idPedido
        -String destino
    }
    class ParadaEntrega {
        -int numero
        -String desde
        -String destino
        -String[] camino
        -int tiempoTramo
        -int tiempoAcumulado
        -String[] idsPedidos
    }
    class RecorridoEntrega {
        -String sede
        -String horaSalida
        -ParadaEntrega[] paradas
        -int tiempoTotal
        -int cantidadPedidosEntregados
        -String[] idsNoAlcanzables
        -String[] explicacionesNoAlcanzables
    }
    class SalidasDiarias {
        <<utility>>
        +salidaParaRegistro(LocalTime horaRegistro)$ Asignacion
        +esHoraSalidaValida(String hora)$ boolean
    }
    class IServicioEstadisticas {
        <<interface>>
    }
    class ServicioEstadisticas {
        -String sede
        -String claveSede
        -IRepositorioVentas repositorio
        +historialVentas() Venta[]
        +historialVentas(LocalDate desde, LocalDate hasta) Venta[]
        +rankingProductos() ResumenProducto[]
        +productoEstrella() ProductoEstrella
        +peoresPedidos(int cantidad) Venta[]
        +montoTotalVendido() double
    }
    class ServicioEntregas {
        -String sede
        -IGestorPedidos gestor
        -IRepositorioVentas repositorio
        +ServicioEntregas(String sede, IGestorPedidos gestor, IRepositorioVentas repositorio)
        +registrarParada(ParadaEntrega parada, String horaSalida, LocalDateTime fechaHora) Venta[]
        +registrarRecorrido(RecorridoEntrega recorrido, LocalDateTime fechaHora) Venta[]
    }
    class IGestorPedidos {
        <<interface>>
    }
    class IRepositorioVentas {
        <<interface>>
    }
    class Ordenamiento {
        <<utility>>
        +ordenar(T[] datos, Comparador comparador)$ T[]
    }
    class Comparador {
        <<interface>>
        +comparar(T a, T b) int
    }
    class ResumenProducto {
        -String codigoProducto
        -String nombreProducto
        -int unidadesVendidas
        -double montoTotal
    }
    class ProductoEstrella
    class Venta
    class Asignacion

    ServicioRutas ..|> IServicioRutas
    ServicioEstadisticas ..|> IServicioEstadisticas
    ServicioRutas --> Grafo
    ServicioRutas *-- "1" PlanificadorEntregas
    CargadorGrafo ..> Grafo : construye
    Dijkstra ..> Grafo : calcula
    Dijkstra ..> ResultadoDijkstra : construye
    Dijkstra ..> ResultadoRuta : construye
    ResultadoDijkstra --> Grafo
    PlanificadorEntregas --> Grafo
    PlanificadorEntregas --> ResultadoDijkstra
    PlanificadorEntregas ..> SolicitudEntrega : recibe
    PlanificadorEntregas ..> ParadaEntrega : calcula
    PlanificadorEntregas ..> RecorridoEntrega : produce
    RecorridoEntrega "1" *-- "0..*" ParadaEntrega : paradas
    PlanificadorEntregas ..> SalidasDiarias : valida salida
    SalidasDiarias ..> Asignacion : devuelve
    ServicioEstadisticas --> IRepositorioVentas
    ServicioEstadisticas ..> Ordenamiento : ordena
    ServicioEstadisticas ..> Comparador : compara
    ServicioEstadisticas ..> Venta : consulta
    ServicioEstadisticas ..> ResumenProducto : produce
    ServicioEntregas --> IGestorPedidos
    ServicioEntregas --> IRepositorioVentas
    ServicioEntregas ..> ParadaEntrega : recibe
    ServicioEntregas ..> RecorridoEntrega : recibe
    ServicioEntregas ..> SalidasDiarias : valida salida
    ServicioEntregas ..> Venta : registra
    ProductoEstrella --|> ResumenProducto
```

`Ordenamiento`, `Dijkstra` y `SalidasDiarias` son clases de utilidad con operaciones estáticas. `ServicioEstadisticas` filtra las ventas por sede antes de calcular sus resultados.
`Asignacion` es la clase anidada `SalidasDiarias.Asignacion`.

## 8. Mensajería y arranque

```mermaid
classDiagram
    class MensajeriaRabbit {
        -ConfigSede config
        -String codigoSede
        -ProcesadorMensajes procesador
        -RespuestasPendientes pendientes
        -TopologiaRabbit topologia
        -String colaRespuestas
        +MensajeriaRabbit(ConfigSede config, IInventarioLocal inventario, ICatalogoGlobal catalogo)
        +iniciar() void
        +cerrar() void
        +estaIniciada() boolean
        +solicitarReserva(String sedeDestino, String idPedido, String codigoProducto, int cantidad) RespuestaReserva
        +confirmarReserva(String sedeDestino, String idPedido, String codigoProducto) void
        +liberarReserva(String sedeDestino, String idPedido, String codigoProducto) void
        +enviarLiberacion(String sedeDestino, String idPedido, String codigoProducto, String idOperacion) void
        +publicarActualizacionStock(String codigoProducto, int cantidadNueva) void
    }
    class ProcesadorMensajes {
        -String codigoSede
        -IInventarioLocal inventario
        -ICatalogoGlobal catalogo
        +procesar(Mensaje mensaje) Mensaje
    }
    class RespuestasPendientes {
        -Entrada[] entradas
        -int cantidad
        +registrar(String correlationId) void
        +esperar(String correlationId, long timeoutMs) Mensaje
        +completar(String correlationId, Mensaje respuesta) boolean
        +cancelar(String correlationId) void
        +getCantidadPendientes() int
    }
    class Entrada {
        -String correlationId
        -Mensaje respuesta
        -boolean completada
    }
    class Mensaje {
        -String id
        -TipoMensaje tipo
        -String sedeOrigen
        -String sedeDestino
        -String correlationId
        -String idPedido
        -String codigoProducto
        -Integer cantidad
        -boolean exito
        -String motivo
        -String fechaHora
        +solicitarReserva(String origen, String destino, String idPedido, String codigoProducto, int cantidad)$ Mensaje
        +respuestaReserva(Mensaje solicitud, String origen, boolean exito, String motivo)$ Mensaje
        +respuestaLiberacion(Mensaje solicitud, String origen, boolean exito, String motivo)$ Mensaje
        +confirmarReserva(String origen, String destino, String idPedido, String codigoProducto)$ Mensaje
        +liberarReserva(String origen, String destino, String idPedido, String codigoProducto)$ Mensaje
        +actualizacionStock(String origen, String codigoProducto, int cantidadNueva)$ Mensaje
        +aJson() String
        +desdeJson(String json)$ Mensaje
    }
    class TipoMensaje {
        <<enumeration>>
        SOLICITAR_RESERVA
        RESPUESTA_RESERVA
        CONFIRMAR_RESERVA
        LIBERAR_RESERVA
        RESPUESTA_LIBERACION
        ACTUALIZACION_STOCK
    }
    class RespuestaReserva {
        -boolean exito
        -String motivo
        -String sede
        +ok(String sede)$ RespuestaReserva
        +rechazo(String sede, String motivo)$ RespuestaReserva
    }
    class TopologiaRabbit {
        -String sufijo
        +exchangeDirecto() String
        +exchangeStock() String
        +colaSede(String codigoSede) String
        +colaStock(String codigoSede) String
    }
    class IMensajeria {
        <<interface>>
    }
    class IMensajeriaLiberaciones {
        <<interface>>
        +enviarLiberacion(String sedeDestino, String idPedido, String codigoProducto, String idOperacion) void
        +establecerOyenteConfirmacionLiberacion(OyenteConfirmacionLiberacion oyente) void
    }
    class IInventarioLocal {
        <<interface>>
    }
    class ICatalogoGlobal {
        <<interface>>
    }
    class ConfigSede {
        -String codigo
        -String nombre
        -int puertoHttp
        -String rabbitHost
        -int rabbitPuerto
        -String rabbitUsuario
        -String rabbitClave
        -int timeoutReservaMs
        -String carpetaDatos
        +cargarDesdeArchivo(Path archivo)$ ConfigSede
        +cargarDesdeRecurso(String nombreRecurso)$ ConfigSede
        +desdeTexto(String texto, String origen)$ ConfigSede
    }
    class Sede {
        -ConfigSede config
        -Grafo grafo
        -ServicioRutas servicioRutas
        -IInventarioLocal inventario
        -ICatalogoGlobal catalogo
        -IRepositorioVentas repositorioVentas
        -ServicioEstadisticas estadisticas
        -IMensajeria mensajeria
        -PersistenciaSede persistencia
        -ServicioPedidos servicioPedidos
        +conInventarioReal(ConfigSede config)$ Sede
        +iniciar() void
        +cerrar() void
        +getServicioPedidos() ServicioPedidos
        +getMensajeria() IMensajeria
    }
    class ArgumentosSede {
        -String codigoSede
        -Path archivoConfig
        +interpretar(String[] args)$ ArgumentosSede
        +cargarConfiguracion() ConfigSede
    }
    class SedesConocidas {
        <<utility>>
        +esCodigoValido(String codigo)$ boolean
        +nombreDe(String codigo)$ String
        +codigos() String[]
    }
    class Main {
        <<utility>>
        +main(String[] args)$ void
    }
    class ServicioEntregas
    class ConsolaSede {
        -Sede sede
        +ConsolaSede(Sede sede, BufferedReader entrada, PrintStream salida)
        +ejecutar() void
        +procesarLinea(String linea) boolean
    }
    class ComandoConsola {
        -String nombre
        -String[] argumentos
        +interpretar(String linea)$ ComandoConsola
        +getArgumento(int i) String
        +getEntero(int i) int
    }

    MensajeriaRabbit ..|> IMensajeria
    MensajeriaRabbit ..|> IMensajeriaLiberaciones
    MensajeriaRabbit *-- ProcesadorMensajes
    MensajeriaRabbit *-- RespuestasPendientes
    RespuestasPendientes *-- "0..*" Entrada
    MensajeriaRabbit --> TopologiaRabbit
    MensajeriaRabbit --> ConfigSede
    MensajeriaRabbit ..> Mensaje : publica y recibe
    ProcesadorMensajes --> IInventarioLocal
    ProcesadorMensajes --> ICatalogoGlobal
    ProcesadorMensajes ..> Mensaje
    RespuestasPendientes ..> Mensaje
    Mensaje --> TipoMensaje
    IMensajeria ..> RespuestaReserva
    IInventarioLocal ..> RespuestaReserva
    Main ..> ArgumentosSede
    Main ..> ConfigSede
    Main ..> Sede : crea conInventarioReal
    Main ..> ConsolaSede : crea
    Main ..> ServicioEntregas : crea para la sede web
    ArgumentosSede ..> ConfigSede
    ArgumentosSede ..> SedesConocidas
    Sede --> ConfigSede
    Sede --> MensajeriaRabbit
    ConsolaSede --> Sede
    ConsolaSede ..> ComandoConsola : interpreta entrada
```

El cliente RabbitMQ y Gson se omiten como dependencias externas. En producción, `Main` inicia la web/API además de `ConsolaSede`; sus clases están en la sección 9.

## 9. Web y acceso

Cada sede sirve su propia página y su API REST con el servidor HTTP del JDK (`com.sun.net.httpserver`). La página no guarda datos: todo lo pide a la API, que usa los servicios reales de la sede. Toda ruta de `/api/`, salvo las de iniciar sesión, pasa antes por `FiltroSesion`.

```mermaid
classDiagram
    class ServidorWeb {
        -ConfigSede config
        -int puertoSolicitado
        -MapaDTO mapa
        -FiltroSesion conSesion
        -FiltroSesion sinSesion
        +ServidorWeb(ServiciosWeb servicios, ServicioAcceso acceso)
        +iniciar() void
        +detener() void
        +estaIniciado() boolean
        +getPuerto() int
        +getUrl() String
    }
    class ServiciosWeb {
        -ConfigSede config
        -Grafo grafo
        -ServicioRutas rutas
        -FuentePendientes pendientes
        -ServicioEntregas entregas
        -ServicioInventario inventario
        -ServicioPedidos pedidos
        -IServicioEstadisticas estadisticas
        +ServiciosWeb(ConfigSede config, Grafo grafo, ServicioRutas rutas, FuentePendientes pendientes, ServicioEntregas entregas, ServicioInventario inventario, ServicioPedidos pedidos, IServicioEstadisticas estadisticas)
    }
    class ManejadorApi {
        <<abstract>>
        -String ruta
        -String[] metodos
        #atender(HttpExchange intercambio)* Object
        +handle(HttpExchange intercambio) void
        ~de(String ruta, Accion accion, String[] metodos)$ ManejadorApi
        ~parametro(HttpExchange intercambio, String nombre)$ String
        ~leerJson(HttpExchange intercambio, Class clase)$ Object
        ~estadoDe(AccesoException e)$ int
    }
    class ApiSede
    class ApiNoEncontrada
    class RecursosEstaticos {
        -String carpeta
        +handle(HttpExchange intercambio) void
    }
    class FiltroSesion {
        -ServicioAcceso acceso
        -String nombreCookie
        -boolean exigeSesion
        +doFilter(HttpExchange intercambio, Chain cadena) void
        ~sesionDe(HttpExchange intercambio, ServicioAcceso acceso, String nombreCookie)$ Sesion
    }
    class Cookies {
        <<utility>>
        ~nombrePara(String codigoSede)$ String
        ~leer(HttpExchange intercambio, String nombre)$ String
        ~escribir(HttpExchange intercambio, String nombre, String token)$ void
        ~borrar(HttpExchange intercambio, String nombre)$ void
    }
    class RespuestaHttp {
        <<utility>>
        ~json(HttpExchange intercambio, int estado, Object cuerpo)$ void
        ~error(HttpExchange intercambio, int estado, String mensaje)$ void
    }
    class ControladorAcceso {
        -ServicioAcceso acceso
        -String nombreCookie
        ~estado(HttpExchange x) Object
        ~entrar(HttpExchange x) Object
        ~salir(HttpExchange x) Object
        ~usarCodigo(HttpExchange x) Object
        ~cuentas(HttpExchange x) Object
        ~cambiarEstado(HttpExchange x) Object
        ~cambiarClave(HttpExchange x) Object
    }
    class ControladorInventario {
        -ServicioInventario inventario
        -String codigoSede
        ~inventarioLocal() ProductoLocalDTO[]
        ~catalogoGlobal() ProductoGlobalDTO[]
        ~agregar(SolicitudAgregar solicitud) ResultadoAgregarDTO
    }
    class ControladorPedidos {
        -ServicioPedidos pedidos
        -Grafo grafo
        ~registrar(SolicitudPedido solicitud) ResultadoPedidoDTO
        ~listar(String filtro) PedidoDTO[]
    }
    class ControladorEntregas {
        -ServicioRutas servicioRutas
        -ServicioEntregas servicioEntregas
        -FuentePendientes fuente
        -Grafo grafo
        ~estado() EstadoEntregasDTO
        ~iniciar(String hora) EstadoEntregasDTO
        ~siguiente() EstadoEntregasDTO
        ~vistaPrevia(String hora) VistaPreviaDTO
        ~ruta(String destino) RutaConsultadaDTO
    }
    class ControladorEstadisticas {
        -IServicioEstadisticas estadisticas
        -ServicioPedidos pedidos
        ~consultar(String desde, String hasta, String peores) EstadisticasDTO
        ~resumen() ResumenDTO
    }
    class FuentePendientes {
        <<interface>>
        +pendientesDeSalida(String horaSalida) SolicitudEntrega[]
    }
    class PedidosFuentePendientes {
        -ServicioPedidos servicioPedidos
        +pendientesDeSalida(String horaSalida) SolicitudEntrega[]
    }
    class ServicioAcceso {
        +int MINUTOS_INACTIVIDAD$
        -String codigoSede
        -AlmacenArchivos almacen
        -ArbolAVL cuentas
        -ArbolAVL sesiones
        -ArbolAVL intentos
        +ServicioAcceso(String codigoSede, Path carpetaDatos)
        +necesitaInstalacion() boolean
        +generarCodigoAcceso() String
        +entrar(String usuario, String clave) String
        +usarCodigoAcceso(String codigo, String nombre, String usuario, String clave) String
        +validar(String token, boolean renovar) Sesion
        +salir(String token) void
        +cuentas() Cuenta[]
        +crearCuenta(Sesion quien, String claveConfirmacion, String nombre, String usuario, String clave) void
        +cambiarEstado(Sesion quien, String claveConfirmacion, String usuario, boolean activa) void
        +cambiarClave(Sesion quien, String claveConfirmacion, String usuario, String claveNueva) void
    }
    class Sesion {
        -String usuario
        -String nombre
        -Instant inicio
        -Instant ultimoUso
        +getUsuario() String
        +getNombre() String
    }
    class RegistroCuenta {
        ~String usuario
        ~String nombre
        ~String sal
        ~String hash
        ~int iteraciones
        ~boolean activa
        ~String creadaEn
        ~String creadaPor
        ~String ultimoIngreso
    }
    class Cuenta {
        +String usuario
        +String nombre
        +boolean activa
        +String creadaEn
        +String creadaPor
        +String ultimoIngreso
    }
    class Contrasenas {
        <<utility>>
        +int ITERACIONES$
        ~nuevaSal(SecureRandom azar)$ String
        ~cifrar(String clave, String sal, int iteraciones)$ String
        ~coincide(String clave, String sal, String hash, int iteraciones)$ boolean
    }
    class AccesoException {
        -Motivo motivo
        -long segundosEspera
        +getMotivo() Motivo
        +getSegundosEspera() long
    }
    class Motivo {
        <<enumeration>>
        SIN_SESION
        CREDENCIALES
        BLOQUEADO
        CODIGO
        CONFIRMACION
    }
    class ServicioPedidos
    class ServicioInventario
    class ServicioRutas
    class ServicioEntregas
    class IServicioEstadisticas {
        <<interface>>
    }
    class PlanificadorEntregas
    class AlmacenArchivos
    class ArbolAVL
    class Grafo

    ServidorWeb ..> ServiciosWeb : recibe
    ServidorWeb *-- ControladorAcceso
    ServidorWeb *-- ControladorInventario
    ServidorWeb *-- ControladorPedidos
    ServidorWeb *-- ControladorEntregas
    ServidorWeb *-- ControladorEstadisticas
    ServidorWeb *-- "2" FiltroSesion
    ServidorWeb ..> ManejadorApi : registra cada ruta
    ServidorWeb ..> RecursosEstaticos : sirve la página
    ServidorWeb ..> ApiNoEncontrada : rutas inexistentes
    ApiSede --|> ManejadorApi
    ManejadorApi ..> RespuestaHttp : responde JSON
    ManejadorApi ..> AccesoException : traduce a 401, 403 o 429
    FiltroSesion --> ServicioAcceso
    FiltroSesion ..> Cookies
    ControladorAcceso --> ServicioAcceso
    ControladorAcceso ..> Cookies
    ControladorInventario --> ServicioInventario
    ControladorPedidos --> ServicioPedidos
    ControladorPedidos --> Grafo : valida el destino
    ControladorEntregas --> ServicioRutas
    ControladorEntregas --> ServicioEntregas
    ControladorEntregas --> FuentePendientes
    ControladorEntregas ..> PlanificadorEntregas : vista previa
    ControladorEstadisticas --> IServicioEstadisticas
    ControladorEstadisticas --> ServicioPedidos
    PedidosFuentePendientes ..|> FuentePendientes
    PedidosFuentePendientes --> ServicioPedidos
    ServicioAcceso --> AlmacenArchivos : acceso/cuentas.json
    ServicioAcceso *-- "3" ArbolAVL : cuentas, sesiones e intentos
    ServicioAcceso ..> RegistroCuenta : guarda
    ServicioAcceso ..> Sesion : crea
    ServicioAcceso ..> Cuenta : devuelve
    ServicioAcceso ..> Contrasenas : cifra y compara
    ServicioAcceso ..> AccesoException : lanza
    AccesoException --> Motivo
```

Notas:
- `ServidorWeb` registra cada ruta de la API con un `ManejadorApi`, casi siempre creado con `ManejadorApi.de(ruta, acción, métodos)`; solo `/api/sede` tiene su propia subclase (`ApiSede`). `ManejadorApi` convierte las excepciones en códigos HTTP y responde siempre en JSON.
- Los controladores usan clases DTO anidadas (`PedidoDTO`, `ProductoGlobalDTO`, `EstadoEntregasDTO`…) para dar a la página solo los datos que necesita; se omiten del diagrama.
- En `ServicioAcceso`, los árboles AVL usan como clave el usuario (`cuentas` e `intentos`) o la huella SHA-256 del token (`sesiones`). `Cuenta` es una clase anidada pública (`ServicioAcceso.Cuenta`): una vista de solo lectura de la cuenta, sin la sal ni el hash.
- `Motivo` es el enumerado anidado `AccesoException.Motivo`.
- `HttpExchange`, `Filter` y `Chain` son clases del servidor HTTP del JDK y se omiten como dependencias externas.

## Leyenda

| Notación | Significado |
|---|---|
| `A --|> B` | Herencia: A extiende B. |
| `A ..|> B` | Implementación de interfaz. |
| `A *-- B` | Composición: B forma parte del ciclo de vida de A. |
| `A o-- B` | Agregación: B se asocia a A, sin propiedad exclusiva. |
| `A --> B : rol` | Asociación mediante referencia o rol indicado. |
| `A ..> B : uso` | Dependencia puntual: creación, parámetro, retorno o uso local. |
| `1`, `0..*`, `1..*` | Multiplicidad en el extremo de la relación. |
| `+`, `-`, `#`, `~` | Público, privado, protegido y de paquete. |
| `$` | Miembro estático en la notación de Mermaid. |
| `<<interface>>`, `<<enumeration>>`, `<<utility>>`, `<<abstract>>` | Interfaz, enumeración, clase utilitaria/estática y clase abstracta. |

## Relaciones importantes y justificación

| Clase A | Relación | Clase B | Justificación |
|---|---|---|---|
| `Main` | dependencia | `Sede` | El punto de entrada crea la instancia mediante `conInventarioReal`. |
| `Sede` | asociación | `ConfigSede` | La sede conserva su configuración y toma de ella el código y carpeta local. |
| `Sede` | asociación | `ServicioPedidos` | La fábrica real crea el gestor, restaura pedidos y lo conecta a persistencia. |
| `Sede` | asociación | `PersistenciaSede` | Toda carga/guardado de negocio usa la carpeta de datos configurada para esa sede. |
| `CatalogoGlobal` | implementación | `ICatalogoGlobal` | Recibe las actualizaciones de stock difundidas por mensajería. |
| `InventarioLocal` | implementación | `IInventarioLocal` | Expone reservas locales al procesador de mensajes y a las demás sedes indirectamente. |
| `ServicioPedidos` | implementación | `IGestorPedidos` | Entregas consulta el detalle y marca el pedido como entregado por este contrato. |
| `ServicioRutas` | implementación | `IServicioRutas` | Pedidos consume la capacidad de validar destinos mediante el contrato. |
| `ServicioEstadisticas` | implementación | `IServicioEstadisticas` | Publica el historial, ranking y métricas de una sede. |
| `MensajeriaRabbit` | implementación | `IMensajeria` | Concreta el transporte y ciclo de vida de mensajes entre sedes. |
| `MensajeriaRabbit` | implementación adicional | `IMensajeriaLiberaciones` | Admite liberar reservas remotas y confirmar el reintento durable. |
| `Pedido` | composición `1` a `0..*` | `DetallePedido` | El pedido guarda y copia su arreglo de detalles; puede estar vacío en estados iniciales/cancelados. |
| `Venta` | composición `1` a `1..*` | `DetalleVenta` | Una venta valida y conserva uno o más detalles, que determinan el monto total. |
| `CatalogoGlobal` | composición | `2 ArbolAVL` | Mantiene índices propios para productos y existencias conocidas. |
| `InventarioLocal` | composición | `2 ArbolAVL` | Mantiene índices propios para existencias y reservas de la sede. |
| `ServicioPedidos` | composición | `NodoPendiente` | Mantiene la lista de pedidos pendientes en nodos privados enlazados. |
| `ServicioPedidos` | asociación a clases concretas | `InventarioLocal`, `CatalogoGlobal` | El código depende directamente de estas implementaciones, no de `IInventarioLocal`/`ICatalogoGlobal`. |
| `ServicioEntregas` | asociación | `IGestorPedidos`, `IRepositorioVentas` | Convierte entregas en ventas sin acoplarse a implementaciones concretas de pedidos/repositorio. |
| `ServicioEstadisticas` | asociación | `IRepositorioVentas` | Consulta el repositorio en cada lectura y filtra las ventas por sede. |
| `ServicioRutas` | composición | `PlanificadorEntregas` | El servicio crea y conserva el planificador para la ubicación de esa sede. |
| `PlanificadorEntregas` | dependencia | `Dijkstra`, `ResultadoDijkstra` | Calcula la ruta más próxima desde cada ubicación durante el recorrido. |
| `MensajeriaRabbit` | composición | `ProcesadorMensajes`, `RespuestasPendientes` | Ambos colaboradores se crean y mantienen dentro del ciclo de la mensajería. |
| `ProcesadorMensajes` | asociación | `IInventarioLocal`, `ICatalogoGlobal` | Aplica solicitudes entrantes a los contratos de inventario y catálogo locales. |
| `PersistenciaSede` | composición | `AlmacenArchivos` | La persistencia crea y conserva el almacén de su carpeta. |
| `RepositorioVentasArchivo` | asociación | `AlmacenArchivos` | Reutiliza el almacén expuesto por `PersistenciaSede` para su archivo `ventas.json`. |
| `Sede` | asociación de callback | `OyenteCambios*` | Conecta las notificaciones de cambios de catálogo/inventario/pedidos con guardados locales. |
| `Main` | dependencia | `ServidorWeb`, `ServicioAcceso` | El punto de entrada crea la web de la sede con sus servicios reales y el servicio de cuentas. |
| `ServidorWeb` | composición | Controladores | Cada controlador atiende las rutas de una pantalla y vive mientras vive el servidor. |
| `FiltroSesion` | asociación | `ServicioAcceso` | Cada petición a la API valida la sesión antes de llegar al controlador. |
| `Controlador*` | asociación | Servicios de la sede | La web usa los mismos servicios que la consola; nunca accede a los archivos ni a otras sedes. |
| `ServicioAcceso` | composición | `3 ArbolAVL` | Indexa cuentas, sesiones e intentos fallidos con la estructura propia, sin colecciones de Java. |
| `ServicioAcceso` | dependencia | `Contrasenas` | Las contraseñas se guardan cifradas con PBKDF2; nunca en texto legible. |

## Defensa de las decisiones de diseño

1. Las interfaces permiten que entregas, rutas, estadísticas y mensajería se comuniquen por contratos en vez de compartir detalles de implementación.
2. `Pedido` compone sus detalles y `Venta` compone los suyos, porque esos elementos forman parte del agregado y se copian con su entidad propietaria.
3. Las dependencias puntuales representan algoritmos que reciben o crean resultados, como Dijkstra, los serializadores y el planificador de entregas.
4. La capa de negocio se separa en catálogo/inventario, pedidos, rutas, entregas y estadísticas; `Sede` ensambla sus implementaciones locales. La capa web solo traduce entre HTTP/JSON y esos servicios.
5. Persistencia abstrae los archivos JSON detrás de `PersistenciaSede` y `AlmacenArchivos`, sin exponerlos a los módulos consumidores.
6. Cada proceso opera con su propia carpeta de datos y coordina las sedes por RabbitMQ; no hay acceso directo al almacenamiento de otra sede.
