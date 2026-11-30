package cr.ac.tec.convitec.persistencia;

import cr.ac.tec.convitec.catalogo.ReservaPersistida;
import cr.ac.tec.convitec.catalogo.StockConocido;
import cr.ac.tec.convitec.modelo.Existencia;
import cr.ac.tec.convitec.modelo.Producto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class PersistenciaSedeTest {
    @TempDir
    Path carpetaTemporal;

    @Test
    void guardaYCargaCatalogoInventarioYReservasTrasCrearOtraInstancia() {
        PersistenciaSede primera = new PersistenciaSede(carpetaTemporal.resolve("ALA").toString());
        Producto producto = new Producto("C01", "Café", "Tueste medio", "Bebidas", 1500);
        primera.guardarCatalogo(new Producto[]{producto},
                new StockConocido[]{new StockConocido("ALA", "C01", 8)});
        primera.guardarInventario(new Existencia[]{new Existencia("C01", 6, 2)},
                new ReservaPersistida[]{new ReservaPersistida("P-1", "C01", 2)});

        PersistenciaSede reabierta = new PersistenciaSede(carpetaTemporal.resolve("ALA").toString());
        PersistenciaSede.CatalogoCargado catalogo = reabierta.cargarCatalogo();
        PersistenciaSede.InventarioCargado inventario = reabierta.cargarInventario(catalogo.getProductos());

        assertTrue(catalogo.existia());
        assertTrue(catalogo.esValido());
        assertEquals("Café", catalogo.getProductos()[0].getNombre());
        assertEquals(1500, catalogo.getProductos()[0].getPrecio());
        assertEquals(8, catalogo.getStocks()[0].getCantidad());
        assertTrue(inventario.esValido());
        assertEquals(new Existencia("C01", 6, 2), inventario.getExistencias()[0]);
        assertEquals("P-1", inventario.getReservas()[0].getIdPedido());
    }

    @Test
    void archivoCorruptoSeApartaYTemporalSobranteSeIgnora() throws IOException {
        Path carpeta = carpetaTemporal.resolve("sede-corrupta");
        Files.createDirectories(carpeta);
        Files.writeString(carpeta.resolve("catalogo.json"), "{ no es json");
        Files.writeString(carpeta.resolve("inventario.json.tmp"), "{\"version\":1}");

        PersistenciaSede persistencia = new PersistenciaSede(carpeta.toString());
        PersistenciaSede.CatalogoCargado carga = persistencia.cargarCatalogo();

        assertTrue(carga.existia());
        assertFalse(carga.esValido());
        assertEquals(0, carga.getProductos().length);
        assertFalse(Files.exists(carpeta.resolve("catalogo.json")));
        assertFalse(Files.exists(carpeta.resolve("inventario.json.tmp")));
        try (DirectoryStream<Path> respaldos =
                     Files.newDirectoryStream(carpeta, "catalogo.json.danado-*")) {
            assertTrue(respaldos.iterator().hasNext());
        }
    }

    @Test
    void carpetasDeSedeQuedanAisladas() {
        PersistenciaSede ala = new PersistenciaSede(carpetaTemporal.resolve("ALA").toString());
        PersistenciaSede lib = new PersistenciaSede(carpetaTemporal.resolve("LIB").toString());
        ala.guardarCatalogo(new Producto[]{new Producto("C01", "Café ALA", "", "Bebidas", 1500)},
                new StockConocido[0]);

        assertTrue(ala.cargarCatalogo().existia());
        assertFalse(lib.cargarCatalogo().existia());
        assertFalse(Files.exists(carpetaTemporal.resolve("LIB").resolve("catalogo.json")));
    }

    @Test
    void liberacionesPendientesSobrevivenReaperturaYSeEliminanAlConfirmar() {
        PersistenciaSede primera = new PersistenciaSede(carpetaTemporal.resolve("ALA").toString());
        primera.registrarLiberacionPendiente(new LiberacionPendiente(
                "LIBERAR-ALA-ALA-0007-LIM-C01", "ALA-0007", "LIM", "C01"));

        PersistenciaSede reabierta = new PersistenciaSede(carpetaTemporal.resolve("ALA").toString());
        LiberacionPendiente[] pendientes = reabierta.cargarLiberacionesPendientes();
        assertEquals(1, pendientes.length);
        assertEquals("ALA-0007", pendientes[0].getIdPedido());
        assertEquals("LIM", pendientes[0].getSedeDestino());
        assertEquals("C01", pendientes[0].getCodigoProducto());

        reabierta.confirmarLiberacionPendiente(pendientes[0].getIdOperacion());
        assertEquals(0, reabierta.cargarLiberacionesPendientes().length);
    }

    @Test
    void erroresDeGuardadoSePropaganComoExcepcionDePersistencia() throws IOException {
        Path rutaArchivo = carpetaTemporal.resolve("no-es-carpeta");
        Files.writeString(rutaArchivo, "ocupado");
        PersistenciaSede persistencia = new PersistenciaSede(rutaArchivo.toString());

        PersistenciaException error = assertThrows(PersistenciaException.class,
                () -> persistencia.guardarCatalogo(new Producto[0], new StockConocido[0]));
        assertTrue(error.getMessage().contains("No se pudo guardar"));
    }
}
