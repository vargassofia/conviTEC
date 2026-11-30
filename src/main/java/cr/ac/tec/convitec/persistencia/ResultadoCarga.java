package cr.ac.tec.convitec.persistencia;

/** Resultado de cargar un archivo; distingue ausencia de corrupción para el fallback inicial. */
public final class ResultadoCarga<T> {
    private final T valor;
    private final boolean existia;
    private final boolean valido;

    ResultadoCarga(T valor, boolean existia, boolean valido) {
        this.valor = valor;
        this.existia = existia;
        this.valido = valido;
    }

    public T getValor() {
        return valor;
    }

    public boolean existia() {
        return existia;
    }

    public boolean esValido() {
        return valido;
    }
}
