package gal.biblioteca.model;

import static gal.biblioteca.i18n.I18n.tr;

/** Usuario do programa (persoal da biblioteca), distinto dos lectores. */
public record Usuario(
        long id,
        String usuario,
        String nome,
        Rol rol,
        boolean activo,
        boolean cambiarContrasinal,
        String ultimoAcceso) {

    /** Roles e permisos. */
    public enum Rol {
        /*i18n*/
        ADMIN("Administración", "Acceso total: configuración, copias de seguridade e usuarios"),
        BIBLIOTECA("Biblioteca", "Empréstimos, catálogo, lectores, consulta e listaxes"),
        CONSULTA("Consulta", "Só consulta do catálogo");

        private final String etiqueta;
        private final String descricion;

        Rol(String etiqueta, String descricion) {
            this.etiqueta = etiqueta;
            this.descricion = descricion;
        }

        public String descricion() {
            return tr(descricion);
        }

        public boolean xestiona() {
            return this == ADMIN || this == BIBLIOTECA;
        }

        public boolean administra() {
            return this == ADMIN;
        }

        @Override
        public String toString() {
            return etiqueta();
        }

        /** Nome traducido ao idioma actual. */
        public String etiqueta() {
            return tr(etiqueta);
        }
    }

    /** Usuario anónimo para o posto de consulta pública (OPAC). */
    public static final Usuario CONSULTA_PUBLICA =
            new Usuario(0, "consulta", "Consulta pública", Rol.CONSULTA, true, false, null);

    public boolean anonimo() {
        return id == 0;
    }

    /** Nome para amosar (traduce o da consulta pública). */
    public String nomeVisible() {
        return anonimo() ? tr("Consulta pública") : nome;
    }
}
