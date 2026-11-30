package cr.ac.tec.convitec.persistencia;

import cr.ac.tec.convitec.catalogo.ReservaPersistida;
import cr.ac.tec.convitec.catalogo.StockConocido;
import cr.ac.tec.convitec.modelo.Existencia;
import cr.ac.tec.convitec.modelo.DetallePedido;
import cr.ac.tec.convitec.modelo.EstadoPedido;
import cr.ac.tec.convitec.modelo.Pedido;
import cr.ac.tec.convitec.modelo.Producto;

import java.nio.file.Path;
import java.time.LocalDateTime;

/** Persistencia de catálogo y existencias de una sola sede. */
public final class PersistenciaSede {
    private static final int VERSION = 1;
    private static final String ARCHIVO_CATALOGO = "catalogo.json";
    private static final String ARCHIVO_INVENTARIO = "inventario.json";
    private static final String ARCHIVO_PEDIDOS = "pedidos.json";
    private static final String ARCHIVO_LIBERACIONES = "liberaciones-pendientes.json";

    private final AlmacenArchivos almacen;

    public PersistenciaSede(String carpeta) {
        if (carpeta == null || carpeta.isBlank()) {
            throw new IllegalArgumentException("La carpeta de datos de la sede es obligatoria");
        }
        almacen = new AlmacenArchivos(Path.of(carpeta));
    }

    public CatalogoCargado cargarCatalogo() {
        ArchivoCatalogo vacio = new ArchivoCatalogo();
        ResultadoCarga<ArchivoCatalogo> carga = almacen.cargar(ARCHIVO_CATALOGO,
                ArchivoCatalogo.class, vacio, PersistenciaSede::catalogoValido);
        if (!carga.esValido()) {
            return new CatalogoCargado(new Producto[0], new StockConocido[0],
                    carga.existia(), false);
        }
        ArchivoCatalogo archivo = carga.getValor();
        Producto[] productos = new Producto[archivo.productos.length];
        for (int i = 0; i < productos.length; i++) {
            RegistroProducto registro = archivo.productos[i];
            productos[i] = new Producto(registro.codigo, registro.nombre, registro.descripcion,
                    registro.categoria, registro.precio);
        }
        StockConocido[] stocks = new StockConocido[archivo.stocks.length];
        for (int i = 0; i < stocks.length; i++) {
            RegistroStock registro = archivo.stocks[i];
            stocks[i] = new StockConocido(registro.sede, registro.codigo, registro.cantidad);
        }
        return new CatalogoCargado(productos, stocks, true, true);
    }

    public InventarioCargado cargarInventario() {
        return cargarInventario(null);
    }

    /** Carga inventario y comprueba que cada código exista en el catálogo restaurado. */
    public InventarioCargado cargarInventario(Producto[] productosCatalogo) {
        ArchivoInventario vacio = new ArchivoInventario();
        ResultadoCarga<ArchivoInventario> carga = almacen.cargar(ARCHIVO_INVENTARIO,
                ArchivoInventario.class, vacio, archivo -> inventarioValido(archivo, productosCatalogo));
        if (!carga.esValido()) {
            return new InventarioCargado(new Existencia[0], new ReservaPersistida[0],
                    carga.existia(), false);
        }
        ArchivoInventario archivo = carga.getValor();
        Existencia[] existencias = new Existencia[archivo.existencias.length];
        for (int i = 0; i < existencias.length; i++) {
            RegistroExistencia registro = archivo.existencias[i];
            existencias[i] = new Existencia(registro.codigo, registro.disponible, registro.reservado);
        }
        ReservaPersistida[] reservas = new ReservaPersistida[archivo.reservas.length];
        for (int i = 0; i < reservas.length; i++) {
            RegistroReserva registro = archivo.reservas[i];
            reservas[i] = new ReservaPersistida(registro.pedido, registro.codigo, registro.cantidad);
        }
        return new InventarioCargado(existencias, reservas, true, true);
    }

    public PedidosCargados cargarPedidos() {
        ArchivoPedidos vacio = new ArchivoPedidos();
        ResultadoCarga<ArchivoPedidos> carga = almacen.cargar(ARCHIVO_PEDIDOS,
                ArchivoPedidos.class, vacio, PersistenciaSede::pedidosValido);
        if (!carga.esValido()) {
            return new PedidosCargados(new Pedido[0], 0, carga.existia(), false);
        }
        RegistroPedido[] registros = carga.getValor().pedidos;
        Pedido[] pedidos = new Pedido[registros.length];
        for (int i = 0; i < pedidos.length; i++) {
            pedidos[i] = registros[i].aPedido();
        }
        return new PedidosCargados(pedidos, carga.getValor().consecutivo, true, true);
    }

    public synchronized void guardarCatalogo(Producto[] productos, StockConocido[] stocks) {
        if (productos == null || stocks == null) {
            throw new IllegalArgumentException("Productos y stocks no pueden ser null");
        }
        ArchivoCatalogo archivo = new ArchivoCatalogo();
        archivo.version = VERSION;
        archivo.productos = new RegistroProducto[productos.length];
        for (int i = 0; i < productos.length; i++) {
            Producto producto = productos[i];
            if (producto == null) {
                throw new IllegalArgumentException("El catálogo contiene un producto null");
            }
            archivo.productos[i] = new RegistroProducto(producto);
        }
        archivo.stocks = new RegistroStock[stocks.length];
        for (int i = 0; i < stocks.length; i++) {
            StockConocido stock = stocks[i];
            if (stock == null) {
                throw new IllegalArgumentException("El catálogo contiene un stock null");
            }
            archivo.stocks[i] = new RegistroStock(stock);
        }
        if (!catalogoValido(archivo)) {
            throw new IllegalArgumentException("El catálogo contiene datos inválidos o repetidos");
        }
        almacen.guardar(ARCHIVO_CATALOGO, archivo);
    }

    public synchronized void guardarInventario(Existencia[] existencias, ReservaPersistida[] reservas) {
        if (existencias == null || reservas == null) {
            throw new IllegalArgumentException("Existencias y reservas no pueden ser null");
        }
        ArchivoInventario archivo = new ArchivoInventario();
        archivo.version = VERSION;
        archivo.existencias = new RegistroExistencia[existencias.length];
        for (int i = 0; i < existencias.length; i++) {
            if (existencias[i] == null) {
                throw new IllegalArgumentException("El inventario contiene una existencia null");
            }
            archivo.existencias[i] = new RegistroExistencia(existencias[i]);
        }
        archivo.reservas = new RegistroReserva[reservas.length];
        for (int i = 0; i < reservas.length; i++) {
            if (reservas[i] == null) {
                throw new IllegalArgumentException("El inventario contiene una reserva null");
            }
            archivo.reservas[i] = new RegistroReserva(reservas[i]);
        }
        if (!inventarioValido(archivo, null)) {
            throw new IllegalArgumentException("El inventario contiene datos inválidos o inconsistentes");
        }
        almacen.guardar(ARCHIVO_INVENTARIO, archivo);
    }

    public synchronized void guardarPedidos(Pedido[] pedidos, int consecutivo) {
        if (pedidos == null || consecutivo < 0) {
            throw new IllegalArgumentException("Pedidos y consecutivo válido son requeridos");
        }
        ArchivoPedidos archivo = new ArchivoPedidos();
        archivo.version = VERSION;
        archivo.consecutivo = consecutivo;
        archivo.pedidos = new RegistroPedido[pedidos.length];
        for (int i = 0; i < pedidos.length; i++) {
            if (pedidos[i] == null) {
                throw new IllegalArgumentException("El historial contiene un pedido null");
            }
            archivo.pedidos[i] = new RegistroPedido(pedidos[i]);
        }
        if (!pedidosValido(archivo)) {
            throw new IllegalArgumentException("El historial contiene pedidos inválidos o duplicados");
        }
        almacen.guardar(ARCHIVO_PEDIDOS, archivo);
    }

    /** Registra durablemente una liberación antes de enviar una reserva remota. */
    public synchronized void registrarLiberacionPendiente(LiberacionPendiente pendiente) {
        if (pendiente == null) {
            throw new IllegalArgumentException("La liberación pendiente no puede ser null");
        }
        LiberacionPendiente[] pendientes = cargarLiberacionesPendientes();
        for (LiberacionPendiente existente : pendientes) {
            if (existente.getIdOperacion().equals(pendiente.getIdOperacion())) {
                if (!existente.getIdPedido().equals(pendiente.getIdPedido())
                        || !existente.getSedeDestino().equals(pendiente.getSedeDestino())
                        || !existente.getCodigoProducto().equals(pendiente.getCodigoProducto())) {
                    throw new PersistenciaException("El id de operación de liberación ya existe con otros datos");
                }
                return;
            }
        }
        LiberacionPendiente[] actualizadas = new LiberacionPendiente[pendientes.length + 1];
        System.arraycopy(pendientes, 0, actualizadas, 0, pendientes.length);
        actualizadas[pendientes.length] = pendiente;
        guardarLiberaciones(actualizadas);
    }

    /** Devuelve las liberaciones que aún no han recibido confirmación remota. */
    public synchronized LiberacionPendiente[] cargarLiberacionesPendientes() {
        ArchivoLiberaciones vacio = new ArchivoLiberaciones();
        ResultadoCarga<ArchivoLiberaciones> carga = almacen.cargar(ARCHIVO_LIBERACIONES,
                ArchivoLiberaciones.class, vacio, PersistenciaSede::liberacionesValidas);
        if (!carga.esValido()) {
            return new LiberacionPendiente[0];
        }
        RegistroLiberacion[] registros = carga.getValor().liberaciones;
        LiberacionPendiente[] pendientes = new LiberacionPendiente[registros.length];
        for (int i = 0; i < registros.length; i++) {
            RegistroLiberacion registro = registros[i];
            pendientes[i] = new LiberacionPendiente(registro.idOperacion, registro.idPedido,
                    registro.sedeDestino, registro.codigoProducto);
        }
        return pendientes;
    }

    /** Borra una intención solo después de recibir la confirmación de la sede destino. */
    public synchronized void confirmarLiberacionPendiente(String idOperacion) {
        if (idOperacion == null || idOperacion.isBlank()) {
            throw new IllegalArgumentException("El id de operación no puede estar vacío");
        }
        LiberacionPendiente[] pendientes = cargarLiberacionesPendientes();
        int conservar = 0;
        for (LiberacionPendiente pendiente : pendientes) {
            if (!pendiente.getIdOperacion().equals(idOperacion)) {
                conservar++;
            }
        }
        if (conservar == pendientes.length) {
            return;
        }
        LiberacionPendiente[] actualizadas = new LiberacionPendiente[conservar];
        int indice = 0;
        for (LiberacionPendiente pendiente : pendientes) {
            if (!pendiente.getIdOperacion().equals(idOperacion)) {
                actualizadas[indice++] = pendiente;
            }
        }
        guardarLiberaciones(actualizadas);
    }

    /** Quita las liberaciones de un pedido que terminó confirmado correctamente. */
    public synchronized void limpiarLiberacionesDelPedido(String idPedido) {
        if (idPedido == null || idPedido.isBlank()) {
            throw new IllegalArgumentException("El id del pedido no puede estar vacío");
        }
        LiberacionPendiente[] pendientes = cargarLiberacionesPendientes();
        int conservar = 0;
        for (LiberacionPendiente pendiente : pendientes) {
            if (!pendiente.getIdPedido().equals(idPedido)) {
                conservar++;
            }
        }
        if (conservar == pendientes.length) {
            return;
        }
        LiberacionPendiente[] actualizadas = new LiberacionPendiente[conservar];
        int indice = 0;
        for (LiberacionPendiente pendiente : pendientes) {
            if (!pendiente.getIdPedido().equals(idPedido)) {
                actualizadas[indice++] = pendiente;
            }
        }
        guardarLiberaciones(actualizadas);
    }

    public AlmacenArchivos getAlmacen() {
        return almacen;
    }

    private void guardarLiberaciones(LiberacionPendiente[] pendientes) {
        ArchivoLiberaciones archivo = new ArchivoLiberaciones();
        archivo.version = VERSION;
        archivo.liberaciones = new RegistroLiberacion[pendientes.length];
        for (int i = 0; i < pendientes.length; i++) {
            archivo.liberaciones[i] = new RegistroLiberacion(pendientes[i]);
        }
        almacen.guardar(ARCHIVO_LIBERACIONES, archivo);
    }

    private static boolean catalogoValido(ArchivoCatalogo archivo) {
        if (archivo.version != VERSION || archivo.productos == null || archivo.stocks == null) {
            return false;
        }
        try {
            for (int i = 0; i < archivo.productos.length; i++) {
                RegistroProducto producto = archivo.productos[i];
                if (producto == null) {
                    return false;
                }
                new Producto(producto.codigo, producto.nombre, producto.descripcion,
                        producto.categoria, producto.precio);
                for (int j = 0; j < i; j++) {
                    if (archivo.productos[j].codigo.equalsIgnoreCase(producto.codigo)) {
                        return false;
                    }
                }
            }
            for (int i = 0; i < archivo.stocks.length; i++) {
                RegistroStock stock = archivo.stocks[i];
                if (stock == null || textoInvalido(stock.sede) || textoInvalido(stock.codigo)
                        || stock.codigo.contains("|") || stock.cantidad < 0
                        || !sedeValida(stock.sede)) {
                    return false;
                }
                for (int j = 0; j < i; j++) {
                    RegistroStock anterior = archivo.stocks[j];
                    if (anterior.sede.equalsIgnoreCase(stock.sede)
                            && anterior.codigo.equalsIgnoreCase(stock.codigo)) {
                        return false;
                    }
                }
            }
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static boolean inventarioValido(ArchivoInventario archivo, Producto[] productosCatalogo) {
        if (archivo.version != VERSION || archivo.existencias == null || archivo.reservas == null) {
            return false;
        }

        try {
            for (int i = 0; i < archivo.existencias.length; i++) {
                RegistroExistencia registro = archivo.existencias[i];
                if (registro == null) {
                    return false;
                }
                new Existencia(registro.codigo, registro.disponible, registro.reservado);
                if (productosCatalogo != null && !contieneProducto(productosCatalogo, registro.codigo)) {
                    return false;
                }
                for (int j = 0; j < i; j++) {
                    if (archivo.existencias[j].codigo.equalsIgnoreCase(registro.codigo)) {
                        return false;
                    }
                }
            }
            for (int i = 0; i < archivo.reservas.length; i++) {
                RegistroReserva reserva = archivo.reservas[i];
                if (reserva == null || textoInvalido(reserva.pedido) || textoInvalido(reserva.codigo)
                        || reserva.pedido.contains("|") || reserva.codigo.contains("|")
                        || reserva.cantidad <= 0) {
                    return false;
                }
                int indiceExistencia = indiceExistencia(archivo.existencias, reserva.codigo);
                if (indiceExistencia < 0) {
                    return false;
                }
                for (int j = 0; j < i; j++) {
                    RegistroReserva anterior = archivo.reservas[j];
                    if (anterior.pedido.equals(reserva.pedido)
                            && anterior.codigo.equalsIgnoreCase(reserva.codigo)) {
                        return false;
                    }
                }
            }
            for (RegistroExistencia existencia : archivo.existencias) {
                long totalReservado = 0;
                for (RegistroReserva reserva : archivo.reservas) {
                    if (reserva.codigo.equalsIgnoreCase(existencia.codigo)) {
                        totalReservado += reserva.cantidad;
                    }
                }
                if (totalReservado != existencia.reservado) {
                    return false;
                }
            }
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static boolean pedidosValido(ArchivoPedidos archivo) {
        if (archivo.version != VERSION || archivo.consecutivo < 0 || archivo.pedidos == null) {
            return false;
        }
        try {
            for (int i = 0; i < archivo.pedidos.length; i++) {
                if (archivo.pedidos[i] == null) {
                    return false;
                }
                Pedido pedido = archivo.pedidos[i].aPedido();
                for (int j = 0; j < i; j++) {
                    if (archivo.pedidos[j].id.equals(pedido.getId())) {
                        return false;
                    }
                }
            }
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static boolean liberacionesValidas(ArchivoLiberaciones archivo) {
        if (archivo.version != VERSION || archivo.liberaciones == null) {
            return false;
        }
        for (int i = 0; i < archivo.liberaciones.length; i++) {
            RegistroLiberacion registro = archivo.liberaciones[i];
            if (registro == null || textoInvalido(registro.idOperacion) || textoInvalido(registro.idPedido)
                    || textoInvalido(registro.codigoProducto) || !sedeValida(registro.sedeDestino)) {
                return false;
            }
            for (int j = 0; j < i; j++) {
                if (archivo.liberaciones[j].idOperacion.equals(registro.idOperacion)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static int indiceExistencia(RegistroExistencia[] existencias, String codigo) {
        for (int i = 0; i < existencias.length; i++) {
            if (existencias[i].codigo.equalsIgnoreCase(codigo)) {
                return i;
            }
        }
        return -1;
    }

    private static boolean contieneProducto(Producto[] productos, String codigo) {
        for (Producto producto : productos) {
            if (producto != null && producto.getCodigo().equalsIgnoreCase(codigo)) {
                return true;
            }
        }
        return false;
    }

    private static boolean textoInvalido(String texto) {
        return texto == null || texto.trim().isEmpty();
    }

    private static boolean sedeValida(String sede) {
        return "ALA".equalsIgnoreCase(sede) || "LIB".equalsIgnoreCase(sede)
                || "LIM".equalsIgnoreCase(sede) || "SJO".equalsIgnoreCase(sede);
    }

    public static final class CatalogoCargado {
        private final Producto[] productos;
        private final StockConocido[] stocks;
        private final boolean existia;
        private final boolean valido;

        private CatalogoCargado(Producto[] productos, StockConocido[] stocks,
                                boolean existia, boolean valido) {
            this.productos = productos;
            this.stocks = stocks;
            this.existia = existia;
            this.valido = valido;
        }

        public Producto[] getProductos() { return productos.clone(); }
        public StockConocido[] getStocks() { return stocks.clone(); }
        public boolean existia() { return existia; }
        public boolean esValido() { return valido; }
    }

    public static final class InventarioCargado {
        private final Existencia[] existencias;
        private final ReservaPersistida[] reservas;
        private final boolean existia;
        private final boolean valido;

        private InventarioCargado(Existencia[] existencias, ReservaPersistida[] reservas,
                                  boolean existia, boolean valido) {
            this.existencias = existencias;
            this.reservas = reservas;
            this.existia = existia;
            this.valido = valido;
        }

        public Existencia[] getExistencias() {
            Existencia[] copia = new Existencia[existencias.length];
            for (int i = 0; i < copia.length; i++) copia[i] = existencias[i].copia();
            return copia;
        }
        public ReservaPersistida[] getReservas() { return reservas.clone(); }
        public boolean existia() { return existia; }
        public boolean esValido() { return valido; }
    }

    public static final class PedidosCargados {
        private final Pedido[] pedidos;
        private final int consecutivo;
        private final boolean existia;
        private final boolean valido;

        private PedidosCargados(Pedido[] pedidos, int consecutivo, boolean existia, boolean valido) {
            this.pedidos = pedidos;
            this.consecutivo = consecutivo;
            this.existia = existia;
            this.valido = valido;
        }

        public Pedido[] getPedidos() {
            Pedido[] copia = new Pedido[pedidos.length];
            for (int i = 0; i < copia.length; i++) copia[i] = pedidos[i].copia();
            return copia;
        }
        public int getConsecutivo() { return consecutivo; }
        public boolean existia() { return existia; }
        public boolean esValido() { return valido; }
    }

    private static final class ArchivoCatalogo {
        int version;
        RegistroProducto[] productos;
        RegistroStock[] stocks;
    }

    private static final class ArchivoInventario {
        int version;
        RegistroExistencia[] existencias;
        RegistroReserva[] reservas;
    }

    private static final class ArchivoPedidos {
        int version;
        int consecutivo;
        RegistroPedido[] pedidos;
    }

    private static final class ArchivoLiberaciones {
        int version;
        RegistroLiberacion[] liberaciones;
    }

    private static final class RegistroLiberacion {
        String idOperacion;
        String idPedido;
        String sedeDestino;
        String codigoProducto;

        RegistroLiberacion() { }
        RegistroLiberacion(LiberacionPendiente pendiente) {
            idOperacion = pendiente.getIdOperacion();
            idPedido = pendiente.getIdPedido();
            sedeDestino = pendiente.getSedeDestino();
            codigoProducto = pendiente.getCodigoProducto();
        }
    }

    private static final class RegistroProducto {
        String codigo;
        String nombre;
        String descripcion;
        String categoria;
        double precio;

        RegistroProducto() { }
        RegistroProducto(Producto producto) {
            codigo = producto.getCodigo();
            nombre = producto.getNombre();
            descripcion = producto.getDescripcion();
            categoria = producto.getCategoria();
            precio = producto.getPrecio();
        }
    }

    private static final class RegistroStock {
        String sede;
        String codigo;
        int cantidad;

        RegistroStock() { }
        RegistroStock(StockConocido stock) {
            sede = stock.getCodigoSede();
            codigo = stock.getCodigoProducto();
            cantidad = stock.getCantidad();
        }
    }

    private static final class RegistroExistencia {
        String codigo;
        int disponible;
        int reservado;

        RegistroExistencia() { }
        RegistroExistencia(Existencia existencia) {
            codigo = existencia.getCodigoProducto();
            disponible = existencia.getCantidadDisponible();
            reservado = existencia.getCantidadReservada();
        }
    }

    private static final class RegistroReserva {
        String pedido;
        String codigo;
        int cantidad;

        RegistroReserva() { }
        RegistroReserva(ReservaPersistida reserva) {
            pedido = reserva.getIdPedido();
            codigo = reserva.getCodigoProducto();
            cantidad = reserva.getCantidad();
        }
    }

    private static final class RegistroPedido {
        String id;
        String sedeOrigen;
        String destino;
        String fechaCreacion;
        String estado;
        String motivoCancelacion;
        String fechaEntrega;
        String[] sedesParticipantes;
        RegistroDetallePedido[] detalles;

        RegistroPedido() { }
        RegistroPedido(Pedido pedido) {
            id = pedido.getId();
            sedeOrigen = pedido.getSedeOrigen();
            destino = pedido.getDestino();
            fechaCreacion = pedido.getFechaCreacion().toString();
            estado = pedido.getEstado().name();
            motivoCancelacion = pedido.getMotivoCancelacion();
            fechaEntrega = pedido.getFechaEntrega() == null ? null : pedido.getFechaEntrega().toString();
            sedesParticipantes = pedido.getSedesParticipantes();
            DetallePedido[] origen = pedido.getDetalles();
            detalles = new RegistroDetallePedido[origen.length];
            for (int i = 0; i < origen.length; i++) {
                detalles[i] = new RegistroDetallePedido(origen[i]);
            }
        }

        Pedido aPedido() {
            if (detalles == null || sedesParticipantes == null || fechaCreacion == null || estado == null) {
                throw new IllegalArgumentException("Pedido sin estado, fecha o arreglos requeridos");
            }
            EstadoPedido estadoPedido = EstadoPedido.valueOf(estado);
            DetallePedido[] reconstruidos = new DetallePedido[detalles.length];
            for (int i = 0; i < detalles.length; i++) {
                RegistroDetallePedido detalle = detalles[i];
                if (detalle == null) {
                    throw new IllegalArgumentException("Detalle de pedido null");
                }
                reconstruidos[i] = new DetallePedido(detalle.codigo, detalle.nombre, detalle.cantidad,
                        detalle.precio, detalle.sedeSurtidora);
            }
            LocalDateTime entrega = fechaEntrega == null ? null : LocalDateTime.parse(fechaEntrega);
            if ((estadoPedido == EstadoPedido.ENTREGADO) != (entrega != null)) {
                throw new IllegalArgumentException("La fecha de entrega no coincide con el estado del pedido");
            }
            Pedido pedido = new Pedido(id, sedeOrigen, destino, LocalDateTime.parse(fechaCreacion),
                    estadoPedido == EstadoPedido.ENTREGADO ? EstadoPedido.CONFIRMADO : estadoPedido,
                    motivoCancelacion, reconstruidos, sedesParticipantes);
            if (estadoPedido == EstadoPedido.ENTREGADO) {
                pedido.marcarEntregado(entrega);
            }
            if (estadoPedido == EstadoPedido.CANCELADO
                    && (motivoCancelacion == null || motivoCancelacion.isBlank())) {
                throw new IllegalArgumentException("El pedido cancelado no tiene motivo");
            }
            return pedido;
        }
    }

    private static final class RegistroDetallePedido {
        String codigo;
        String nombre;
        int cantidad;
        double precio;
        String sedeSurtidora;

        RegistroDetallePedido() { }
        RegistroDetallePedido(DetallePedido detalle) {
            codigo = detalle.getCodigoProducto();
            nombre = detalle.getNombre();
            cantidad = detalle.getCantidad();
            precio = detalle.getPrecioUnitario();
            sedeSurtidora = detalle.getSedeSurtidora();
        }
    }
}
