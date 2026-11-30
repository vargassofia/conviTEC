package cr.ac.tec.convitec.persistencia;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Predicate;

/** Almacén JSON local con reemplazo atómico y apartamiento de archivos inválidos. */
public final class AlmacenArchivos {
    private static final DateTimeFormatter SUFIJO_CORRUPCION =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");

    private final Path carpeta;
    private final Gson gson = new Gson();

    public AlmacenArchivos(Path carpeta) {
        if (carpeta == null) {
            throw new IllegalArgumentException("La carpeta de datos no puede ser null");
        }
        this.carpeta = carpeta.toAbsolutePath().normalize();
        limpiarTemporales();
    }

    public Path getCarpeta() {
        return carpeta;
    }

    public synchronized <T> ResultadoCarga<T> cargar(String nombre, Class<T> tipo, T vacio,
                                                        Predicate<T> validador) {
        Path archivo = resolver(nombre);
        boolean existia = Files.exists(archivo);
        if (!existia) {
            return new ResultadoCarga<>(vacio, false, false);
        }
        String contenido;
        try {
            contenido = Files.readString(archivo, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new PersistenciaException("No se pudo leer " + archivo + ": " + e.getMessage(), e);
        }
        try {
            T valor = gson.fromJson(contenido, tipo);
            if (valor == null || !validador.test(valor)) {
                throw new JsonParseException("El contenido no cumple el formato esperado");
            }
            return new ResultadoCarga<>(valor, true, true);
        } catch (RuntimeException e) {
            apartarDanado(archivo, e);
            return new ResultadoCarga<>(vacio, true, false);
        }
    }

    public synchronized void guardar(String nombre, Object valor) {
        if (valor == null) {
            throw new IllegalArgumentException("No se puede guardar un valor null");
        }
        Path destino = resolver(nombre);
        Path temporal = destino.resolveSibling(destino.getFileName() + ".tmp");
        try {
            Files.createDirectories(carpeta);
            Files.writeString(temporal, gson.toJson(valor), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
            try {
                Files.move(temporal, destino, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporal, destino, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new PersistenciaException("No se pudo guardar " + destino + ": " + e.getMessage(), e);
        } finally {
            try {
                Files.deleteIfExists(temporal);
            } catch (IOException ignored) {
                // El siguiente arranque vuelve a eliminar temporales sobrantes.
            }
        }
    }

    private Path resolver(String nombre) {
        if (nombre == null || !nombre.matches("[A-Za-z0-9._-]+\\.json")) {
            throw new IllegalArgumentException("Nombre de archivo JSON inválido: " + nombre);
        }
        Path archivo = carpeta.resolve(nombre).normalize();
        if (!archivo.getParent().equals(carpeta)) {
            throw new IllegalArgumentException("El archivo debe permanecer dentro de la carpeta de la sede");
        }
        return archivo;
    }

    private void limpiarTemporales() {
        if (!Files.isDirectory(carpeta)) {
            return;
        }
        try (DirectoryStream<Path> temporales = Files.newDirectoryStream(carpeta, "*.json.tmp")) {
            for (Path temporal : temporales) {
                Files.deleteIfExists(temporal);
            }
        } catch (IOException e) {
            throw new PersistenciaException("No se pudieron limpiar temporales en " + carpeta, e);
        }
    }

    private void apartarDanado(Path archivo, Exception causa) {
        String marca = LocalDateTime.now().format(SUFIJO_CORRUPCION);
        Path respaldo = archivo.resolveSibling(archivo.getFileName() + ".danado-" + marca);
        int intento = 1;
        while (Files.exists(respaldo)) {
            respaldo = archivo.resolveSibling(archivo.getFileName() + ".danado-" + marca + "-" + intento++);
        }
        try {
            Files.move(archivo, respaldo);
            System.err.println("Aviso: archivo JSON dañado apartado como " + respaldo.getFileName()
                    + "; se inicia con datos vacíos. " + causa.getMessage());
        } catch (IOException e) {
            throw new PersistenciaException("No se pudo apartar el archivo dañado " + archivo, e);
        }
    }
}
