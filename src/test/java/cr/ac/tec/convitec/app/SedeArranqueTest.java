package cr.ac.tec.convitec.app;

import cr.ac.tec.convitec.app.ConsolaSedeTest.MensajeriaFalsa;
import cr.ac.tec.convitec.catalogo.CatalogoGlobal;
import cr.ac.tec.convitec.catalogo.InventarioLocal;
import cr.ac.tec.convitec.config.ConfigSede;
import cr.ac.tec.convitec.config.SedesConocidas;
import cr.ac.tec.convitec.grafo.ResultadoRuta;
import cr.ac.tec.convitec.mensajeria.RespuestaReserva;
import cr.ac.tec.convitec.pedidos.ResultadoPedido;
import cr.ac.tec.convitec.pedidos.SolicitudLinea;
import cr.ac.tec.convitec.modelo.Venta;
import cr.ac.tec.convitec.persistencia.LiberacionPendiente;
import cr.ac.tec.convitec.persistencia.PersistenciaSede;
import cr.ac.tec.convitec.servicios.IMensajeriaLiberaciones;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifica el arranque de las fábricas real y de demostración con mensajería falsa, sin RabbitMQ.
 *
 * Comprueba el arranque real con persistencia y conserva las verificaciones de compatibilidad
 * de las dependencias de demostración.
 */
class SedeArranqueTest {

    @TempDir
    Path carpetaTemporal;

    @Test
    void fabricaRealConectaInventarioCatalogoYPublicaStockInicial() {
        ConfigSede config = configTemporal("ALA", "Alajuela");
        MensajeriaFalsa mensajeria = new MensajeriaFalsa();
        Sede sede = Sede.conInventarioReal(config, mensajeria);

        assertInstanceOf(InventarioLocal.class, sede.getInventario());
        assertInstanceOf(CatalogoGlobal.class, sede.getCatalogo());
        assertNotNull(sede.getServicioInventario());
        assertEquals(8, ((InventarioLocal) sede.getInventario()).obtenerDisponible("C01"));

        sede.iniciar();
        assertEquals(7, mensajeria.actualizaciones);
        assertEquals(8, ((CatalogoGlobal) sede.getCatalogo()).disponibilidadDe("C01")[0]
                .getCantidadDisponible());
        sede.cerrar();
    }

    @Test
    void fabricaRealRestauraElStockYLasReservasTrasCerrarYSedeNueva() {
        ConfigSede config = configTemporal("ALA", "Alajuela");
        Sede primera = Sede.conInventarioReal(config, new MensajeriaFalsa());
        InventarioLocal inventarioPrimero = (InventarioLocal) primera.getInventario();
        inventarioPrimero.agregarUnidades("C01", 4);
        assertTrue(inventarioPrimero.reservar("PED-REINICIO", "C01", 2).isExito());
        ResultadoPedido pedido = primera.getServicioPedidos().registrarPedido("Heredia",
                new SolicitudLinea[]{new SolicitudLinea("C01", 1)});
        assertTrue(pedido.isAceptado());
        primera.cerrar();

        MensajeriaFalsa mensajeriaReabierta = new MensajeriaFalsa();
        Sede reabierta = Sede.conInventarioReal(config, mensajeriaReabierta);
        InventarioLocal inventarioReabierto = (InventarioLocal) reabierta.getInventario();
        assertEquals(9, inventarioReabierto.obtenerDisponible("C01"));
        assertEquals(2, inventarioReabierto.consultar("C01").getCantidadReservada());
        assertEquals(1, inventarioReabierto.exportarReservas().length);
        assertEquals(1, reabierta.getServicioPedidos().getContadorIds());
        assertEquals("ALA-0001", reabierta.getServicioPedidos().listarHistorial()[0].getId());
        assertEquals(1, reabierta.getServicioPedidos().listarPendientes().length);
        reabierta.iniciar();
        assertEquals(7, mensajeriaReabierta.actualizaciones);
        assertEquals(9, ((CatalogoGlobal) reabierta.getCatalogo()).disponibilidadDe("C01")[0]
                .getCantidadDisponible());
        reabierta.cerrar();
    }

    @Test
    void archivosExistentesNoSeReemplazanPorElStockInicial() throws IOException {
        Path carpeta = carpetaTemporal.resolve("SJO");
        Files.createDirectories(carpeta);
        Files.writeString(carpeta.resolve("catalogo.json"),
                "{\"version\":1,\"productos\":[],\"stocks\":[]}");
        Sede sede = Sede.conInventarioReal(configTemporal("SJO", "San José"),
                new MensajeriaFalsa());

        assertEquals(0, ((CatalogoGlobal) sede.getCatalogo()).listarCatalogo().length);
        assertEquals(0, ((InventarioLocal) sede.getInventario()).listarExistencias().length);
        sede.cerrar();
    }

    @Test
    void corrupcionApartaArchivoYArrancaSinStockInicial() throws IOException {
        Path carpeta = carpetaTemporal.resolve("LIM");
        Files.createDirectories(carpeta);
        Files.writeString(carpeta.resolve("catalogo.json"), "{ corrupto");
        Sede sede = Sede.conInventarioReal(configTemporal("LIM", "Limón"),
                new MensajeriaFalsa());

        assertEquals(0, ((CatalogoGlobal) sede.getCatalogo()).listarCatalogo().length);
        assertEquals(0, ((InventarioLocal) sede.getInventario()).listarExistencias().length);
        assertFalse(Files.exists(carpeta.resolve("catalogo.json")));
        sede.cerrar();
    }

    @Test
    void alIniciarReenviaLiberacionesPendientesYLasRetiraTrasElAcuse() {
        ConfigSede config = configTemporal("ALA", "Alajuela");
        PersistenciaSede persistencia = new PersistenciaSede(config.getCarpetaDatos());
        String idOperacion = "LIBERAR-ALA-ALA-0007-LIM-C01";
        persistencia.registrarLiberacionPendiente(
                new LiberacionPendiente(idOperacion, "ALA-0007", "LIM", "C01"));
        MensajeriaLiberacionFalsa mensajeria = new MensajeriaLiberacionFalsa();

        Sede sede = Sede.conInventarioReal(config, mensajeria);
        sede.iniciar();

        assertEquals(1, mensajeria.liberacionesEnviadas);
        assertEquals(idOperacion, mensajeria.ultimoIdOperacion);
        assertEquals(0, persistencia.cargarLiberacionesPendientes().length);
        sede.cerrar();
    }

    private ConfigSede configTemporal(String codigo, String nombre) {
        return new ConfigSede(codigo, nombre, 8082, "localhost", 5672, "guest", "guest",
                5000, carpetaTemporal.resolve(codigo).toString());
    }

    private static final class MensajeriaLiberacionFalsa implements
            cr.ac.tec.convitec.servicios.IMensajeria, IMensajeriaLiberaciones {
        private OyenteConfirmacionLiberacion oyente;
        private int liberacionesEnviadas;
        private String ultimoIdOperacion;

        @Override public void iniciar() { }
        @Override public void cerrar() { }
        @Override public RespuestaReserva solicitarReserva(String sedeDestino, String idPedido,
                                                            String codigoProducto, int cantidad) {
            return RespuestaReserva.ok(sedeDestino);
        }
        @Override public void confirmarReserva(String sedeDestino, String idPedido, String codigoProducto) { }
        @Override public void liberarReserva(String sedeDestino, String idPedido, String codigoProducto) { }
        @Override public void publicarActualizacionStock(String codigoProducto, int cantidadNueva) { }

        @Override
        public void enviarLiberacion(String sedeDestino, String idPedido, String codigoProducto,
                                     String idOperacion) {
            liberacionesEnviadas++;
            ultimoIdOperacion = idOperacion;
            oyente.confirmada(idOperacion);
        }

        @Override
        public void establecerOyenteConfirmacionLiberacion(OyenteConfirmacionLiberacion oyente) {
            this.oyente = oyente;
        }
    }

    @Test
    void lasCuatroSedesArrancanYCierran() {
        String[] codigos = SedesConocidas.codigos();
        for (int i = 0; i < codigos.length; i++) {
            String codigo = codigos[i];
            ConfigSede config = ConfigSede.cargarDesdeRecurso("sedes/sede-" + codigo + ".properties");
            MensajeriaFalsa mensajeria = new MensajeriaFalsa();

            Sede sede = Sede.conDemostracion(config, mensajeria);
            sede.iniciar();
            assertTrue(sede.estaIniciada(), codigo + " no quedó iniciada");
            assertEquals(1, mensajeria.inicios);

            // Todas las piezas existen
            assertNotNull(sede.getInventario(), codigo + ": falta inventario");
            assertNotNull(sede.getCatalogo(), codigo + ": falta catálogo");
            assertNotNull(sede.getRepositorioVentas(), codigo + ": falta repositorio de ventas");
            assertNotNull(sede.getServicioRutas());
            assertNotNull(sede.getEstadisticas());
            assertSame(mensajeria, sede.getMensajeria());

            // Rutas: la sede está en el grafo
            ResultadoRuta aSiMisma = sede.getServicioRutas().caminoMasCorto(sede.getNombre(), sede.getNombre());
            assertEquals(0, aSiMisma.getTiempoTotal());

            sede.cerrar();
            sede.cerrar(); // dos veces no falla
            assertEquals(1, mensajeria.cierres);
            assertFalse(sede.estaIniciada());
        }
    }

    @Test
    void contratosBasicosDeLasDependencias() {
        ConfigSede config = ConfigSede.cargarDesdeRecurso("sedes/sede-ALA.properties");
        Sede sede = Sede.conDemostracion(config, new MensajeriaFalsa());
        sede.iniciar();
        try {
            // IInventarioLocal: un producto que no existe se rechaza con motivo, sin excepción
            RespuestaReserva r = sede.getInventario().reservar("PRUEBA-ARRANQUE", "NO-EXISTE-999", 1);
            assertNotNull(r);
            assertFalse(r.isExito());
            assertNotNull(r.getMotivo());

            // IInventarioLocal: confirmar y liberar sobre una reserva inexistente no fallan (idempotentes)
            assertDoesNotThrow(() -> sede.getInventario().liberar("PRUEBA-ARRANQUE", "NO-EXISTE-999"));
            assertDoesNotThrow(() -> sede.getInventario().liberar("PRUEBA-ARRANQUE", "NO-EXISTE-999"));
            assertDoesNotThrow(() -> sede.getInventario().confirmar("PRUEBA-ARRANQUE", "NO-EXISTE-999"));

            // ICatalogoGlobal: recibir una actualización de otra sede no falla
            assertDoesNotThrow(() -> sede.getCatalogo().actualizarStock("LIM", "B01", 3));

            // IRepositorioVentas: listar nunca devuelve null; buscar algo inexistente da null
            Venta[] ventas = sede.getRepositorioVentas().listar();
            assertNotNull(ventas);
            assertNull(sede.getRepositorioVentas().buscarPorIdPedido("PRUEBA-ARRANQUE-NO-EXISTE"));

            // Estadísticas funcionan sobre el repositorio de la sede
            assertNotNull(sede.getEstadisticas().historialVentas());
        } finally {
            sede.cerrar();
        }
    }

    @Test
    void sinConfiguracionNoArranca() {
        assertThrows(IllegalArgumentException.class, () -> Sede.conDemostracion(null));
        assertThrows(IllegalArgumentException.class, () -> Sede.conDemostracion(null, new MensajeriaFalsa()));
    }
}
