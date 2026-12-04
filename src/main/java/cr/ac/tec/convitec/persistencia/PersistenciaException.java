package cr.ac.tec.convitec.persistencia;

/** Error claro de lectura, recuperación o guardado de datos locales. */
public final class PersistenciaException extends RuntimeException {
    public PersistenciaException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }

    public PersistenciaException(String mensaje) {
        super(mensaje);
    }
}
