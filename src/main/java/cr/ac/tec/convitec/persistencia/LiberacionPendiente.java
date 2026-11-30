package cr.ac.tec.convitec.persistencia;

/** Identifica una liberación remota que aún no tiene confirmación. */
public final class LiberacionPendiente {
    private final String idOperacion;
    private final String idPedido;
    private final String sedeDestino;
    private final String codigoProducto;

    public LiberacionPendiente(String idOperacion, String idPedido, String sedeDestino, String codigoProducto) {
        this.idOperacion = validar(idOperacion, "El id de operación");
        this.idPedido = validar(idPedido, "El id del pedido");
        this.sedeDestino = validar(sedeDestino, "La sede destino");
        this.codigoProducto = validar(codigoProducto, "El código del producto");
    }

    public String getIdOperacion() {
        return idOperacion;
    }

    public String getIdPedido() {
        return idPedido;
    }

    public String getSedeDestino() {
        return sedeDestino;
    }

    public String getCodigoProducto() {
        return codigoProducto;
    }

    private static String validar(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(campo + " no puede estar vacío");
        }
        return valor.trim();
    }
}
