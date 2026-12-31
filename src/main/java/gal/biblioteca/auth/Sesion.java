package gal.biblioteca.auth;

import static gal.biblioteca.i18n.I18n.tr;

import gal.biblioteca.db.DataException;
import gal.biblioteca.model.Usuario;

/** Usuario con sesión iniciada neste posto. */
public final class Sesion {

    private static volatile Usuario actual;

    private Sesion() {
    }

    public static void iniciar(Usuario u) {
        actual = u;
    }

    public static void pechar() {
        actual = null;
    }

    public static Usuario actual() {
        return actual;
    }

    /** Id do usuario para rexistrar nas operacións (null se non hai sesión ou é anónima). */
    public static Long idUsuario() {
        Usuario u = actual;
        return u == null || u.anonimo() ? null : u.id();
    }

    public static boolean podeXestionar() {
        Usuario u = actual;
        return u != null && u.rol().xestiona();
    }

    public static boolean podeAdministrar() {
        Usuario u = actual;
        return u != null && u.rol().administra();
    }

    /**
     * Comproba permisos de xestión. Se non hai sesión (p. ex. probas ou uso
     * sen interface) non se aplica a restrición.
     */
    public static void requirirXestion() {
        if (actual != null && !actual.rol().xestiona()) {
            throw new DataException(tr("Non ten permiso para esta operación."));
        }
    }

    public static void requirirAdmin() {
        if (actual != null && !actual.rol().administra()) {
            throw new DataException(tr("Esta operación só está dispoñible para administración."));
        }
    }
}
