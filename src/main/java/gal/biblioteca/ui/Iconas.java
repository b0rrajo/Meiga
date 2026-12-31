package gal.biblioteca.ui;

import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.shape.FillRule;
import javafx.scene.shape.SVGPath;

/**
 * Iconas vectoriais propias de Meiga, debuxadas sobre unha grella de 24×24.
 * A cor tómase do CSS (clase "icona"), polo que se adaptan a botóns e separadores.
 */
public enum Iconas {
    EMPRESTIMOS("M4 7h11.2l-2.6-2.6L14 3l5 5-5 5-1.4-1.4L15.2 9H4z"
            + "M20 15H8.8l2.6-2.6L10 11l-5 5 5 5 1.4-1.4L8.8 17H20z", false),
    CATALOGO("M3 4h4v16H3z M9 4h4v16H9z M15.2 5.1l3.9-1 4 15.5-3.9 1z M2 21h20v1.5H2z", false),
    LECTORES("M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8z M4 20c0-3.3 3.6-6 8-6s8 2.7 8 6v1H4z", false),
    CONSULTA("M10 3a7 7 0 0 1 5.6 11.2l5.1 5.1-1.4 1.4-5.1-5.1A7 7 0 1 1 10 3z"
            + "M10 5a5 5 0 1 0 0 10 5 5 0 0 0 0-10z", true),
    LISTAXES("M4 20V11h3.5v9z M10.25 20V4h3.5v16z M16.5 20v-6H20v6z M2 21h20v1.5H2z", false),
    UTILIDADES("M3 5h18v2H3z M3 11h18v2H3z M3 17h18v2H3z M6.5 3h3.5v6H6.5z M14 9h3.5v6H14z M9 15h3.5v6H9z", false),
    USUARIOS("M9 11a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7z M2 20c0-3 3.1-5 7-5s7 2 7 5v1H2z"
            + "M16.5 11a3 3 0 1 0 0-6 3 3 0 0 0 0 6z"
            + "M17.5 14.2c2.6.4 4.5 2 4.5 4.3V21h-4.2c0-2.6-.9-4.9-2.4-6.3.7-.3 1.4-.5 2.1-.5z", false),
    ENGADIR("M11 5h2v6h6v2h-6v6h-2v-6H5v-2h6z", false),
    EDITAR("M4 17.2V20h2.8l9.4-9.4-2.8-2.8z M17.7 9.1l-2.8-2.8 1.8-1.8a1 1 0 0 1 1.4 0l1.4 1.4a1 1 0 0 1 0 1.4z",
            false),
    ELIMINAR("M7 7h10l-1 13H8z M5 4h14v2H5z M10 2h4v2h-4z", false),
    EXPORTAR("M11 3h2v9.2l3.3-3.3 1.4 1.4L12 16l-5.7-5.7 1.4-1.4 3.3 3.3z M4 18h16v3H4z", false),
    IMPORTAR("M11 16V6.8L7.7 10.1 6.3 8.7 12 3l5.7 5.7-1.4 1.4L13 6.8V16z M4 18h16v3H4z", false),
    GARDAR("M5 3h11l4 4v13a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1z"
            + "M7 5v4h8V5z M12 13a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5z", true),
    CHAVE("M7 10V8a5 5 0 0 1 10 0v2h1a1 1 0 0 1 1 1v9a1 1 0 0 1-1 1H6a1 1 0 0 1-1-1v-9a1 1 0 0 1 1-1z"
            + "M9 10h6V8a3 3 0 0 0-6 0z M11 14h2v4h-2z", true),
    SAIR("M5 3h9v2H7v14h7v2H5z M16 7l5 5-5 5-1.4-1.4 2.6-2.6H9v-2h8.2l-2.6-2.6z", false),
    ENTRAR("M10 3h9v18h-9v-2h7V5h-7z M10 7l5 5-5 5-1.4-1.4 2.6-2.6H3v-2h8.2L8.6 8.4z", false),
    RENOVAR("M12 4a8 8 0 0 1 7.4 5H17v2h6V5h-2v2.3A10 10 0 0 0 2 12h2a8 8 0 0 1 8-8z"
            + "M12 20a8 8 0 0 1-7.4-5H7v-2H1v6h2v-2.3A10 10 0 0 0 22 12h-2a8 8 0 0 1-8 8z", false),
    COPIA("M12 3c4.4 0 8 1.3 8 3v12c0 1.7-3.6 3-8 3s-8-1.3-8-3V6c0-1.7 3.6-3 8-3z"
            + "M12 5c-3.5 0-6 .9-6 1s2.5 1 6 1 6-.9 6-1-2.5-1-6-1z", true),
    IMPRIMIR("M6 2h12v5H6z M4 8h16a2 2 0 0 1 2 2v7h-4v-3H6v3H2v-7a2 2 0 0 1 2-2z M7 15h10v7H7z M9 17h6v1.2H9z", true),
    CARNE("M2 5h20v14H2z M4 7v10h16V7z M6 9h5v6H6z M13 9.5h5v1.6h-5z M13 12.5h4v1.6h-4z", true),
    IDIOMA("M12 2a10 10 0 1 1 0 20a10 10 0 1 1 0-20z M12 4a8 8 0 1 0 0 16a8 8 0 1 0 0-16z"
            + "M11 3h2v18h-2z M3 11h18v2H3z M5 6.5h14v1.6H5z M5 15.9h14v1.6H5z", false),
    ESTRELA("M12 2l2.9 6.6 7.1.6-5.4 4.7 1.6 7L12 17.3 5.8 21l1.6-7L2 9.2l7.1-.6z", false);

    private final String path;
    private final boolean evenOdd;

    Iconas(String path, boolean evenOdd) {
        this.path = path;
        this.evenOdd = evenOdd;
    }

    /** Nodo da icona co tamaño indicado en píxeles. */
    public Node nodo(double tamano) {
        SVGPath p = new SVGPath();
        p.setContent(path);
        p.setFillRule(evenOdd ? FillRule.EVEN_ODD : FillRule.NON_ZERO);
        p.getStyleClass().add("icona");
        double escala = tamano / 24.0;
        p.setScaleX(escala);
        p.setScaleY(escala);
        return new Group(p);
    }

    public Node nodo() {
        return nodo(16);
    }
}
