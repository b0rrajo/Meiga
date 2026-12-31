package gal.biblioteca.i18n;

import java.util.Locale;

/**
 * Idiomas da interface. O español é o idioma por defecto; o resto son as
 * linguas cooficiais de España. O código fonte está escrito en galego, que
 * serve de clave para as traducións.
 */
public enum Idioma {
    ES("es", "Español", "ES"),
    GL("gl", "Galego", "ES"),
    CA("ca", "Català / Valencià", "ES"),
    EU("eu", "Euskara", "ES"),
    OC("oc", "Aranés", "ES");

    public static final Idioma POR_DEFECTO = ES;

    /** Código ISO 639-1 (o mesmo que usa o instalador). */
    public final String codigo;
    /** Nome do idioma no propio idioma (para os selectores). */
    public final String nome;
    private final String pais;

    Idioma(String codigo, String nome, String pais) {
        this.codigo = codigo;
        this.nome = nome;
        this.pais = pais;
    }

    public Locale locale() {
        return Locale.of(codigo, pais);
    }

    /** Admite "gl", "gl_ES", "gl-ES", "GL", "galego"... Devolve null se non o recoñece. */
    public static Idioma desde(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        String v = valor.trim().toLowerCase(Locale.ROOT);
        for (Idioma i : values()) {
            if (v.equals(i.codigo) || v.startsWith(i.codigo + "_") || v.startsWith(i.codigo + "-")
                    || v.equalsIgnoreCase(i.name()) || v.equalsIgnoreCase(i.nome)) {
                return i;
            }
        }
        return switch (v) {
            case "castellano", "spanish", "español", "espanol" -> ES;
            case "gallego", "galician" -> GL;
            case "catalan", "catalán", "valencià", "valenciano", "valencian" -> CA;
            case "vasco", "euskera", "basque" -> EU;
            case "occitan", "occitano", "aranes", "aranés" -> OC;
            default -> null;
        };
    }

    @Override
    public String toString() {
        return nome;
    }
}
