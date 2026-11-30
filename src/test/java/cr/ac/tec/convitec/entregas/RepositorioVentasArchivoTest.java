package cr.ac.tec.convitec.entregas;

import cr.ac.tec.convitec.modelo.DetalleVenta;
import cr.ac.tec.convitec.modelo.Venta;
import cr.ac.tec.convitec.persistencia.PersistenciaSede;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class RepositorioVentasArchivoTest {
    @TempDir
    Path carpetaTemporal;

    @Test
    void sobreviveReaperturaYRechazaVentaDuplicada() {
        PersistenciaSede persistencia = new PersistenciaSede(carpetaTemporal.toString());
        RepositorioVentasArchivo repositorio = new RepositorioVentasArchivo(persistencia);
        Venta venta = new Venta("V-1", "P-1", "ALA", "Heredia",
                LocalDateTime.parse("2026-11-30T11:30:00"), "11:00",
                new DetalleVenta[]{new DetalleVenta("C01", "Café", 2, 1500)}, 30);
        repositorio.guardar(venta);

        RepositorioVentasArchivo reabierto = new RepositorioVentasArchivo(
                new PersistenciaSede(carpetaTemporal.toString()));

        assertEquals(1, reabierto.listar().length);
        assertEquals(venta.getIdVenta(), reabierto.buscarPorIdPedido("P-1").getIdVenta());
        assertEquals(3000, reabierto.listar()[0].getMontoTotal());
        assertThrows(IllegalStateException.class, () -> reabierto.guardar(venta));
    }
}
