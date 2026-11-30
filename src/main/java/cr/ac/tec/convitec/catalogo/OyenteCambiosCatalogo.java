package cr.ac.tec.convitec.catalogo;

import cr.ac.tec.convitec.modelo.Producto;

/** Recibe una copia completa del catálogo y los stocks conocidos después de un cambio. */
@FunctionalInterface
public interface OyenteCambiosCatalogo {
    void alCambiar(Producto[] productos, StockConocido[] stocks);
}
