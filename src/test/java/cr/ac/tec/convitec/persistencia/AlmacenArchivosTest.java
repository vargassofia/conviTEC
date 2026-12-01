package cr.ac.tec.convitec.persistencia;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class AlmacenArchivosTest {

    @TempDir
    Path carpeta;

    /**
     * Dato de ejemplo para las pruebas. AlmacenArchivos guarda cualquier objeto como JSON,
     * así que no hace falta usar una clase del programa.
     */
    private static final class RegistroPrueba {
        int version = 1;
        int valor;

        RegistroPrueba() {
            // Para Gson
        }

        RegistroPrueba(int valor) {
            this.valor = valor;
        }
    }

    /** Carga un arreglo de RegistroPrueba con la API actual: vacío si no existe o está dañado. */
    private static ResultadoCarga<RegistroPrueba[]> cargarPrueba(AlmacenArchivos almacen, String nombre) {
        return almacen.cargar(nombre, RegistroPrueba[].class, new RegistroPrueba[0], registros -> true);
    }

    @Test
    void guardaYCargaArregloYArchivoInexistenteEsVacio() {
        AlmacenArchivos almacen = new AlmacenArchivos(carpeta);
        RegistroPrueba[] registros = {new RegistroPrueba(14)};
        almacen.guardar("meta.json", registros);
        assertEquals(14, cargarPrueba(almacen, "meta.json").getValor()[0].valor);

        ResultadoCarga<RegistroPrueba[]> inexistente = cargarPrueba(almacen, "no-existe.json");
        assertEquals(0, inexistente.getValor().length);
        assertFalse(inexistente.existia());
    }

    @Test
    void contenidoVacioTruncadoYTipoIncorrectoSeAislanComoDanados() throws IOException {
        AlmacenArchivos almacen = new AlmacenArchivos(carpeta);
        String[] invalidos = {"", "[{\"version\":", "{\"version\":1}"};
        String[] archivos = {"vacio.json", "truncado.json", "tipo.json"};
        for (int i = 0; i < archivos.length; i++) {
            Files.writeString(carpeta.resolve(archivos[i]), invalidos[i]);
            ResultadoCarga<RegistroPrueba[]> resultado = cargarPrueba(almacen, archivos[i]);
            assertEquals(0, resultado.getValor().length);
            assertTrue(resultado.existia());
            assertFalse(resultado.esValido());
            assertFalse(Files.exists(carpeta.resolve(archivos[i])));
        }
        int archivosAislados = 0;
        try (DirectoryStream<Path> apartados = Files.newDirectoryStream(carpeta, "*.json.danado-*")) {
            for (Path apartado : apartados) {
                assertTrue(Files.isRegularFile(apartado));
                archivosAislados++;
            }
        }
        assertEquals(3, archivosAislados);
    }

    @Test
    void eliminaTemporalDeEscrituraInterrumpida() throws IOException {
        Path temporal = carpeta.resolve("inventario.json.tmp");
        Files.writeString(temporal, "[incompleto");
        AlmacenArchivos almacen = new AlmacenArchivos(carpeta); // limpia los temporales al crearse
        assertFalse(Files.exists(temporal));
        ResultadoCarga<RegistroExistencia[]> resultado = almacen.cargar("inventario.json",
                RegistroExistencia[].class, new RegistroExistencia[0], registros -> true);
        assertEquals(0, resultado.getValor().length);
        assertFalse(resultado.existia());
    }

    @Test
    void datosDesconocidosEnRegistroSeConservanParaMigracionCompatible() throws IOException {
        Files.writeString(carpeta.resolve("meta.json"),
                "[{\"version\":1,\"valor\":9,\"campoFuturo\":\"ignorado\"}]");
        AlmacenArchivos almacen = new AlmacenArchivos(carpeta);
        assertEquals(9, cargarPrueba(almacen, "meta.json").getValor()[0].valor);
    }

    @Test
    void errorDeEscrituraSeInformaComoPersistenciaException() throws IOException {
        Path archivoComoCarpeta = carpeta.resolve("no-es-carpeta");
        Files.writeString(archivoComoCarpeta, "archivo");
        AlmacenArchivos almacen = new AlmacenArchivos(archivoComoCarpeta);
        assertThrows(PersistenciaException.class,
                () -> almacen.guardar("meta.json", new RegistroPrueba[]{new RegistroPrueba(1)}));
    }

    @Test
    void escriturasConcurrentesDejanUnJsonCompleto() throws InterruptedException {
        AlmacenArchivos almacen = new AlmacenArchivos(carpeta);
        int hilos = 8;
        CountDownLatch inicio = new CountDownLatch(1);
        CountDownLatch fin = new CountDownLatch(hilos);
        AtomicReference<Throwable> error = new AtomicReference<>();
        for (int i = 0; i < hilos; i++) {
            int valor = i;
            new Thread(() -> {
                try {
                    inicio.await();
                    for (int vuelta = 0; vuelta < 30; vuelta++) {
                        almacen.guardar("meta.json", new RegistroPrueba[]{new RegistroPrueba(valor + vuelta)});
                    }
                } catch (Throwable e) {
                    error.compareAndSet(null, e);
                } finally {
                    fin.countDown();
                }
            }).start();
        }
        inicio.countDown();
        fin.await();
        assertNull(error.get());
        ResultadoCarga<RegistroPrueba[]> resultado = cargarPrueba(almacen, "meta.json");
        assertTrue(resultado.esValido());
        assertEquals(1, resultado.getValor().length);
    }
}
