package gal.biblioteca.model;

import static gal.biblioteca.i18n.I18n.tr;

/** Exemplar físico dun fondo, identificado polo número de rexistro (código de barras). */
public record Exemplar(
        long id,
        long fondoId,
        String rexistro,
        String signatura,
        String localizacion,
        boolean baixa,
        boolean prestado,
        String titulo,
        String autor) {

    public String estado() {
        if (baixa) {
            return tr("De baixa");
        }
        return prestado ? tr("Prestado") : tr("Dispoñible");
    }
}
