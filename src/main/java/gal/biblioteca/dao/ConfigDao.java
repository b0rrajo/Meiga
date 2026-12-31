package gal.biblioteca.dao;

import static gal.biblioteca.i18n.I18n.tr;

import gal.biblioteca.auth.Sesion;
import gal.biblioteca.db.Jdbc;

/** Parámetros da biblioteca gardados na táboa config. */
public class ConfigDao {

    public static final String NOME_BIBLIOTECA = "nome_biblioteca";
    public static final String DIAS_EMPRESTIMO = "dias_emprestimo";
    public static final String MAX_EMPRESTIMOS = "max_emprestimos";
    public static final String MAX_RENOVACIONS = "max_renovacions";
    /** "1" = biblioteca escolar (cursos, grupos, alumnado...); "0" = biblioteca xeral. */
    public static final String MODULO_ESCOLAR = "modulo_escolar";

    public String get(String clave, String porDefecto) {
        return Jdbc.one("SELECT valor FROM config WHERE clave = ?", rs -> rs.getString(1), clave)
                .filter(v -> !v.isBlank())
                .orElse(porDefecto);
    }

    public int getInt(String clave, int porDefecto) {
        try {
            return Integer.parseInt(get(clave, String.valueOf(porDefecto)).trim());
        } catch (NumberFormatException e) {
            return porDefecto;
        }
    }

    public void set(String clave, String valor) {
        Sesion.requirirAdmin();
        Jdbc.update("INSERT INTO config(clave, valor) VALUES(?, ?) "
                + "ON CONFLICT(clave) DO UPDATE SET valor = excluded.valor", clave, valor);
    }

    public String nomeBiblioteca() {
        return get(NOME_BIBLIOTECA, moduloEscolar() ? tr("Biblioteca escolar") : tr("Biblioteca"));
    }

    /** As bases de datos anteriores a esta opción eran todas escolares: por defecto, activado. */
    public boolean moduloEscolar() {
        return !"0".equals(get(MODULO_ESCOLAR, "1").trim());
    }

    public void setModuloEscolar(boolean activo) {
        set(MODULO_ESCOLAR, activo ? "1" : "0");
    }

    /** Subtítulo da aplicación segundo o tipo de biblioteca. */
    public String lema() {
        return moduloEscolar() ? tr("Xestión da biblioteca escolar") : tr("Xestión de bibliotecas");
    }

    public int diasEmprestimo() {
        return getInt(DIAS_EMPRESTIMO, 15);
    }

    public int maxEmprestimos() {
        return getInt(MAX_EMPRESTIMOS, 3);
    }

    public int maxRenovacions() {
        return getInt(MAX_RENOVACIONS, 1);
    }
}
