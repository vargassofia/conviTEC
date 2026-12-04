package cr.ac.tec.convitec.catalogo;

/** Última cantidad conocida de un producto en una sede. */
public final class StockConocido {
    private final String codigoSede;
    private final String codigoProducto;
    private final int cantidad;

    public StockConocido(String codigoSede, String codigoProducto, int cantidad) {
        this.codigoSede = codigoSede;
        this.codigoProducto = codigoProducto;
        this.cantidad = cantidad;
    }

    public String getCodigoSede() {
        return codigoSede;
    }

    public String getCodigoProducto() {
        return codigoProducto;
    }

    public int getCantidad() {
        return cantidad;
    }
}
