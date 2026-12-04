package cr.ac.tec.convitec.catalogo;

import cr.ac.tec.convitec.modelo.Existencia;

/** Recibe una copia completa del inventario y sus reservas después de un cambio. */
@FunctionalInterface
public interface OyenteCambiosInventario {
    void alCambiar(Existencia[] existencias, ReservaPersistida[] reservas);
}
