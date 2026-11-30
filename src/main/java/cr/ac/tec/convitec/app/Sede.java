package cr.ac.tec.convitec.app;

import cr.ac.tec.convitec.catalogo.CatalogoGlobal;
import cr.ac.tec.convitec.catalogo.ExistenciaInventario;
import cr.ac.tec.convitec.catalogo.InventarioLocal;
import cr.ac.tec.convitec.catalogo.ServicioInventario;
import cr.ac.tec.convitec.catalogo.StockConocido;
import cr.ac.tec.convitec.config.ConfigSede;
import cr.ac.tec.convitec.config.SedesConocidas;
import cr.ac.tec.convitec.demo.CatalogoGlobalDemo;
import cr.ac.tec.convitec.demo.InventarioDemo;
import cr.ac.tec.convitec.entregas.RepositorioVentasArchivo;
import cr.ac.tec.convitec.entregas.RepositorioVentasMemoria;
import cr.ac.tec.convitec.estadisticas.ServicioEstadisticas;
import cr.ac.tec.convitec.grafo.CargadorGrafo;
import cr.ac.tec.convitec.grafo.Grafo;
import cr.ac.tec.convitec.grafo.GrafoException;
import cr.ac.tec.convitec.mensajeria.MensajeriaRabbit;
import cr.ac.tec.convitec.modelo.Existencia;
import cr.ac.tec.convitec.modelo.Producto;
import cr.ac.tec.convitec.persistencia.LiberacionPendiente;
import cr.ac.tec.convitec.persistencia.PersistenciaSede;
import cr.ac.tec.convitec.pedidos.ServicioPedidos;
import cr.ac.tec.convitec.pedidos.OyenteLiberacionesPendientes;
import cr.ac.tec.convitec.rutas.ServicioRutas;
import cr.ac.tec.convitec.servicios.ICatalogoGlobal;
import cr.ac.tec.convitec.servicios.IInventarioLocal;
import cr.ac.tec.convitec.servicios.IMensajeria;
import cr.ac.tec.convitec.servicios.IMensajeriaLiberaciones;
import cr.ac.tec.convitec.servicios.IRepositorioVentas;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Todo lo de UNA sede, armado a partir de su ConfigSede: grafo y rutas, ventas, estadísticas,
 * inventario, catálogo global y mensajería. La fábrica real usa persistencia local por sede.
 *
 * La ruta de producción arma el inventario real mediante conInventarioReal(config). La fábrica
 * conDemostracion se conserva para compatibilidad con pruebas y ejemplos anteriores.
 *
 * Uso:
 *   Sede sede = Sede.conInventarioReal(config);
 *   sede.iniciar();   // conecta a RabbitMQ
 *   ...
 *   sede.cerrar();    // seguro aunque se llame dos veces
 */
public class Sede {

    // Filas: LIB, ALA, SJO, LIM. Columnas: productos en el orden de CODIGOS_PRODUCTO.
    private static final String[] CODIGOS_PRODUCTO = {"A01", "B01", "C01", "F01", "G01", "P01", "S01"};
    private static final int[][] STOCKS_INICIALES = {
            {15, 0, 10, 0, 20, 0, 0},
            {10, 0, 8, 0, 0, 12, 0},
            {0, 0, 12, 0, 5, 0, 6},
            {20, 5, 0, 10, 0, 0, 0}
    };

    private final ConfigSede config;
    private final Grafo grafo;
    private final ServicioRutas servicioRutas;
    private final IInventarioLocal inventario;
    private final ICatalogoGlobal catalogo;
    private final IRepositorioVentas repositorioVentas;
    private final ServicioEstadisticas estadisticas;
    private final IMensajeria mensajeria;
    private final ServicioInventario servicioInventario;
    private final PersistenciaSede persistencia;
    private ServicioPedidos servicioPedidos;
    private ScheduledExecutorService reintentosLiberacion;

    private boolean iniciada;
    private boolean cerrada;

    /**
     * Sede con implementaciones de demostración, conservada para compatibilidad con pruebas y ejemplos.
     */
    public static Sede conDemostracion(ConfigSede config) {
        return conDemostracion(config, null);
    }

    /** Crea una sede real y restaura sus datos desde la carpeta exclusiva de su configuración. */
    public static Sede conInventarioReal(ConfigSede config) {
        return conInventarioReal(config, null);
    }

    /** Fábrica con inventario real y mensajería sustituible para pruebas. */
    static Sede conInventarioReal(ConfigSede config, IMensajeria mensajeria) {
        if (config == null) {
            throw new IllegalArgumentException("La sede necesita su configuración.");
        }

        PersistenciaSede persistencia = new PersistenciaSede(config.getCarpetaDatos());
        PersistenciaSede.CatalogoCargado catalogoGuardado = persistencia.cargarCatalogo();
        Producto[] productos = catalogoGuardado.existia()
                ? catalogoGuardado.getProductos() : productosIniciales();
        StockConocido[] stocks = catalogoGuardado.existia()
                ? catalogoGuardado.getStocks() : new StockConocido[0];
        CatalogoGlobal catalogo = new CatalogoGlobal();
        catalogo.cargarEstado(productos, stocks);

        InventarioLocal inventario = new InventarioLocal(catalogo);
        PersistenciaSede.InventarioCargado inventarioGuardado =
                persistencia.cargarInventario(catalogo.exportarProductos());
        Existencia[] existencias;
        if (inventarioGuardado.existia()) {
            existencias = inventarioGuardado.getExistencias();
        } else {
            existencias = crearExistenciasIniciales(config.getCodigo(), catalogo);
        }
        inventario.cargarExistencias(existencias);
        if (inventarioGuardado.esValido()) {
            inventario.cargarReservas(inventarioGuardado.getReservas());
        }

        IRepositorioVentas repositorioVentas = new RepositorioVentasArchivo(persistencia);
        IMensajeria mensajeriaSede = mensajeria == null
                ? new MensajeriaRabbit(config, inventario, catalogo) : mensajeria;
        if (mensajeriaSede instanceof IMensajeriaLiberaciones mensajeriaLiberaciones) {
            mensajeriaLiberaciones.establecerOyenteConfirmacionLiberacion(
                    persistencia::confirmarLiberacionPendiente);
        }
        Sede sede = new Sede(config, inventario, catalogo, repositorioVentas, mensajeriaSede, persistencia);

        inventario.establecerOyenteCambios(persistencia::guardarInventario);
        catalogo.establecerOyenteCambios(persistencia::guardarCatalogo);
        ServicioPedidos pedidos = new ServicioPedidos(config.getNombre(), config.getCodigo(),
                inventario, catalogo, mensajeriaSede, sede.getServicioRutas());
        PersistenciaSede.PedidosCargados pedidosGuardados = persistencia.cargarPedidos();
        if (pedidosGuardados.existia()) {
            pedidos.cargarPedidos(pedidosGuardados.getPedidos(), pedidosGuardados.getConsecutivo());
        }
        sede.servicioPedidos = pedidos;
        pedidos.establecerOyenteCambios(persistencia::guardarPedidos);
        pedidos.establecerOyenteLiberaciones(new OyenteLiberacionesPendientes() {
            @Override
            public void registrar(String idOperacion, String idPedido, String sedeDestino,
                                  String codigoProducto) {
                persistencia.registrarLiberacionPendiente(
                        new LiberacionPendiente(idOperacion, idPedido, sedeDestino, codigoProducto));
            }

            @Override
            public void limpiarPedido(String idPedido) {
                persistencia.limpiarLiberacionesDelPedido(idPedido);
            }
        });
        pedidos.recuperarPedidosIncompletos();

        if (!catalogoGuardado.existia()) {
            persistencia.guardarCatalogo(catalogo.exportarProductos(), catalogo.exportarStocksConocidos());
        }
        if (!inventarioGuardado.existia()) {
            persistencia.guardarInventario(inventario.exportarExistencias(), inventario.exportarReservas());
        }
        return sede;
    }

    private static Existencia[] crearExistenciasIniciales(String codigoSede, CatalogoGlobal catalogo) {
        int indiceSede = indiceSede(codigoSede);
        Existencia[] existencias = new Existencia[CODIGOS_PRODUCTO.length];
        int cantidad = 0;
        for (int i = 0; i < CODIGOS_PRODUCTO.length; i++) {
            if (!catalogo.contieneProducto(CODIGOS_PRODUCTO[i])) {
                continue;
            }
            int stock = STOCKS_INICIALES[indiceSede][i];
            existencias[cantidad++] = new Existencia(CODIGOS_PRODUCTO[i], stock);
            catalogo.actualizarStock(codigoSede, CODIGOS_PRODUCTO[i], stock);
        }
        Existencia[] resultado = new Existencia[cantidad];
        System.arraycopy(existencias, 0, resultado, 0, cantidad);
        return resultado;
    }

    /**
     * Arma la sede con las implementaciones de demostración.
     *
     * @param mensajeria null = MensajeriaRabbit real; las pruebas pasan una falsa (SedeArranqueTest).
     */
    static Sede conDemostracion(ConfigSede config, IMensajeria mensajeria) {
        if (config == null) {
            throw new IllegalArgumentException("La sede necesita su configuración.");
        }

        IInventarioLocal inventario = InventarioDemo.paraSede(config.getCodigo());

        ICatalogoGlobal catalogo = new CatalogoGlobalDemo();

        // Esta fábrica de compatibilidad usa repositorio en memoria; conInventarioReal usa archivos.
        IRepositorioVentas repositorioVentas = new RepositorioVentasMemoria();

        // La fábrica demo no crea pedidos ni registra entregas; la fábrica real restaura ServicioPedidos.

        if (mensajeria == null) {
            return new Sede(config, inventario, catalogo, repositorioVentas);
        }
        return new Sede(config, inventario, catalogo, repositorioVentas, mensajeria);
    }

    /** Sede con mensajería RabbitMQ real. */
    public Sede(ConfigSede config, IInventarioLocal inventario, ICatalogoGlobal catalogo,
                IRepositorioVentas repositorioVentas) {
        this(config, inventario, catalogo, repositorioVentas,
                config == null ? null : new MensajeriaRabbit(config, inventario, catalogo));
    }

    /**
     * Sede con otra mensajería (por ejemplo una falsa en las pruebas, sin RabbitMQ).
     *
     * @throws IllegalArgumentException si algo es nulo.
     * @throws GrafoException           si el nombre de la sede no existe en el grafo de rutas.
     */
    public Sede(ConfigSede config, IInventarioLocal inventario, ICatalogoGlobal catalogo,
                IRepositorioVentas repositorioVentas, IMensajeria mensajeria) {
        this(config, inventario, catalogo, repositorioVentas, mensajeria, null);
    }

    private Sede(ConfigSede config, IInventarioLocal inventario, ICatalogoGlobal catalogo,
                 IRepositorioVentas repositorioVentas, IMensajeria mensajeria,
                 PersistenciaSede persistencia) {
        if (config == null || inventario == null || catalogo == null || repositorioVentas == null
                || mensajeria == null) {
            throw new IllegalArgumentException("La sede necesita configuración, inventario, catálogo, "
                    + "repositorio de ventas y mensajería (ninguno puede ser nulo).");
        }
        this.config = config;
        this.grafo = CargadorGrafo.cargarDesdeRecurso("rutas.json");
        if (!grafo.existeVertice(config.getNombre())) {
            throw new GrafoException("La sede '" + config.getNombre() + "' (sede.nombre) no existe en el mapa "
                    + "de rutas. Revise el archivo de configuración.");
        }
        this.servicioRutas = new ServicioRutas(grafo, config.getNombre());
        this.inventario = inventario;
        this.catalogo = catalogo;
        this.repositorioVentas = repositorioVentas;
        this.estadisticas = new ServicioEstadisticas(config.getNombre(), repositorioVentas);
        this.mensajeria = mensajeria;
        this.persistencia = persistencia;
        this.servicioInventario = inventario instanceof InventarioLocal inventarioReal
                && catalogo instanceof CatalogoGlobal catalogoReal
                ? new ServicioInventario(inventarioReal, catalogoReal, mensajeria) : null;
    }

    /**
     * Conecta la mensajería. Lanza MensajeriaException si el broker no está disponible.
     *
     * @throws IllegalStateException si la sede ya se cerró.
     */
    public synchronized void iniciar() {
        if (cerrada) {
            throw new IllegalStateException("La sede " + config.getCodigo() + " ya se cerró.");
        }
        if (!iniciada) {
            mensajeria.iniciar();
            try {
                enviarLiberacionesPendientes();
                iniciarReintentosLiberacion();
                publicarStockInicial();
                iniciada = true;
            } catch (RuntimeException e) {
                detenerReintentosLiberacion();
                mensajeria.cerrar();
                throw e;
            }
        }
    }

    private void enviarLiberacionesPendientes() {
        if (persistencia == null || !(mensajeria instanceof IMensajeriaLiberaciones mensajeriaLiberaciones)) {
            return;
        }
        for (LiberacionPendiente pendiente : persistencia.cargarLiberacionesPendientes()) {
            try {
                mensajeriaLiberaciones.enviarLiberacion(pendiente.getSedeDestino(), pendiente.getIdPedido(),
                        pendiente.getCodigoProducto(), pendiente.getIdOperacion());
            } catch (RuntimeException error) {
                System.err.println("[ConviTEC " + config.getCodigo() + "] No se pudo reenviar la liberación "
                        + pendiente.getIdOperacion() + ": " + error.getMessage());
            }
        }
    }

    private void iniciarReintentosLiberacion() {
        if (persistencia == null || !(mensajeria instanceof IMensajeriaLiberaciones)
                || reintentosLiberacion != null) {
            return;
        }
        reintentosLiberacion = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread hilo = new Thread(runnable, "reintentos-liberacion-" + config.getCodigo());
            hilo.setDaemon(true);
            return hilo;
        });
        reintentosLiberacion.scheduleWithFixedDelay(() -> {
            if (!cerrada) {
                enviarLiberacionesPendientes();
            }
        }, 5, 5, TimeUnit.SECONDS);
    }

    private void detenerReintentosLiberacion() {
        if (reintentosLiberacion != null) {
            reintentosLiberacion.shutdownNow();
            reintentosLiberacion = null;
        }
    }

    private void publicarStockInicial() {
        if (servicioInventario == null) {
            return;
        }
        for (ExistenciaInventario existencia : servicioInventario.consultarInventarioLocal()) {
            catalogo.actualizarStock(config.getCodigo(), existencia.getCodigoProducto(),
                    existencia.getCantidadDisponible());
            mensajeria.publicarActualizacionStock(existencia.getCodigoProducto(),
                    existencia.getCantidadDisponible());
        }
    }

    private static Producto[] productosIniciales() {
        return new Producto[]{
                new Producto("A01", "Agua", "", "Bebidas", 600),
                new Producto("B01", "Bebida", "", "Bebidas", 1000),
                new Producto("C01", "Café", "", "Bebidas", 1500),
                new Producto("F01", "Fruta", "", "Comidas", 700),
                new Producto("G01", "Galletas", "", "Comidas", 800),
                new Producto("P01", "Pan", "", "Comidas", 1000),
                new Producto("S01", "Sándwich", "", "Comidas", 2500)
        };
    }

    private static int indiceSede(String codigoSede) {
        String[] codigosSede = SedesConocidas.codigos();
        for (int i = 0; i < codigosSede.length; i++) {
            if (codigosSede[i].equals(codigoSede)) {
                return i;
            }
        }
        throw new IllegalArgumentException("Código de sede desconocido: " + codigoSede);
    }

    /** Cierra la mensajería. Se puede llamar varias veces (por ejemplo, desde el shutdown hook). */
    public synchronized void cerrar() {
        if (cerrada) {
            return;
        }
        cerrada = true;
        iniciada = false;
        detenerReintentosLiberacion();
        RuntimeException error = null;
        try {
            guardarEstadoFinal();
        } catch (RuntimeException e) {
            error = e;
        } finally {
            try {
                mensajeria.cerrar();
            } catch (RuntimeException e) {
                if (error == null) {
                    error = e;
                } else {
                    error.addSuppressed(e);
                }
            }
        }
        if (error != null) {
            throw error;
        }
    }

    private void guardarEstadoFinal() {
        if (persistencia == null || !(inventario instanceof InventarioLocal inventarioReal)
                || !(catalogo instanceof CatalogoGlobal catalogoReal)) {
            return;
        }
        persistencia.guardarInventario(inventarioReal.exportarExistencias(),
                inventarioReal.exportarReservas());
        persistencia.guardarCatalogo(catalogoReal.exportarProductos(),
                catalogoReal.exportarStocksConocidos());
        if (servicioPedidos != null) {
            persistencia.guardarPedidos(servicioPedidos.exportarPedidos(),
                    servicioPedidos.getContadorIds());
        }
    }

    public synchronized boolean estaIniciada() {
        return iniciada;
    }

    // ------------------------------------------------------------------
    // Getters (para la consola y la interfaz web)
    // ------------------------------------------------------------------

    public ConfigSede getConfig() {
        return config;
    }

    public String getCodigo() {
        return config.getCodigo();
    }

    /** Nombre de la sede en el grafo ("Alajuela"). */
    public String getNombre() {
        return config.getNombre();
    }

    public Grafo getGrafo() {
        return grafo;
    }

    public ServicioRutas getServicioRutas() {
        return servicioRutas;
    }

    public IInventarioLocal getInventario() {
        return inventario;
    }

    public ICatalogoGlobal getCatalogo() {
        return catalogo;
    }

    public IRepositorioVentas getRepositorioVentas() {
        return repositorioVentas;
    }

    public ServicioEstadisticas getEstadisticas() {
        return estadisticas;
    }

    public IMensajeria getMensajeria() {
        return mensajeria;
    }

    /** Fachada del inventario real; null en sedes armadas con implementaciones de demostración. */
    public ServicioInventario getServicioInventario() {
        return servicioInventario;
    }

    /** Servicio de pedidos real restaurado para esta sede; null en la fábrica de demostración. */
    public ServicioPedidos getServicioPedidos() {
        return servicioPedidos;
    }
}
