package gal.biblioteca.dao;

import static gal.biblioteca.i18n.I18n.tr;

import gal.biblioteca.auth.Sesion;
import gal.biblioteca.db.DataException;
import gal.biblioteca.db.Jdbc;
import gal.biblioteca.model.Exemplar;
import gal.biblioteca.model.Fondo;
import gal.biblioteca.util.Texto;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Catálogo: fondos (obras) e exemplares. Inclúe as buscas do OPAC. */
public class FondoDao {

    /** Campos polos que se pode buscar no OPAC. */
    public enum Campo {
        CALQUERA(/*i18n*/ "Calquera campo",
                "coalesce(f.titulo,'') || ' ' || coalesce(f.autor,'') || ' ' || coalesce(f.materia,'') || ' ' || "
                        + "coalesce(f.editorial,'') || ' ' || coalesce(f.isbn,'') || ' ' || coalesce(f.cdu,'') || ' ' || "
                        + "coalesce(f.notas,'')"),
        TITULO(/*i18n*/ "Título", "f.titulo"),
        AUTOR(/*i18n*/ "Autor", "f.autor"),
        MATERIA(/*i18n*/ "Materia", "f.materia"),
        EDITORIAL(/*i18n*/ "Editorial", "f.editorial"),
        CDU("CDU", "f.cdu"),
        ISBN("ISBN", "replace(f.isbn,'-','')");

        private final String etiqueta;
        final String expr;

        Campo(String etiqueta, String expr) {
            this.etiqueta = etiqueta;
            this.expr = expr;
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

    /** Tipos de busca, como no OPAC do Meiga. */
    public enum Modo {
        PALABRAS(/*i18n*/ "Contén as palabras"),
        COMEZA(/*i18n*/ "Comeza por (lista alfabética)"),
        FRASE(/*i18n*/ "Frase exacta");

        private final String etiqueta;

        Modo(String etiqueta) {
            this.etiqueta = etiqueta;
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

    private static final String SELECT_FONDO = """
            SELECT f.*,
              (SELECT count(*) FROM exemplares e WHERE e.fondo_id = f.id AND e.baixa = 0) AS n_ex,
              (SELECT count(*) FROM exemplares e WHERE e.fondo_id = f.id AND e.baixa = 0
                 AND NOT EXISTS (SELECT 1 FROM emprestimos m
                                 WHERE m.exemplar_id = e.id AND m.data_devolucion IS NULL)) AS n_disp
            FROM fondos f
            """;

    private static final String SELECT_EXEMPLAR = """
            SELECT e.*, f.titulo, f.autor,
              EXISTS (SELECT 1 FROM emprestimos m
                      WHERE m.exemplar_id = e.id AND m.data_devolucion IS NULL) AS prestado
            FROM exemplares e JOIN fondos f ON f.id = e.fondo_id
            """;

    // ---------------------------------------------------------------- fondos

    /** Lista do catálogo filtrada por palabras en calquera campo (filtro baleiro = todo). */
    public List<Fondo> listar(String filtro) {
        return buscar(Campo.CALQUERA, Modo.PALABRAS, filtro);
    }

    public List<Fondo> buscar(Campo campo, Modo modo, String texto) {
        StringBuilder sql = new StringBuilder(SELECT_FONDO);
        List<Object> params = new ArrayList<>();
        String expr = "norm(" + campo.expr + ")";
        String t = Texto.normalizar(texto);
        if (campo == Campo.ISBN) {
            t = t.replace("-", "");
        }
        if (!t.isEmpty()) {
            switch (modo) {
                case PALABRAS -> {
                    List<String> where = new ArrayList<>();
                    for (String p : Texto.palabras(t)) {
                        where.add(expr + " LIKE ? ESCAPE '\\'");
                        params.add("%" + Texto.escaparLike(p) + "%");
                    }
                    sql.append(" WHERE ").append(String.join(" AND ", where));
                }
                case COMEZA -> {
                    sql.append(" WHERE ").append(expr).append(" LIKE ? ESCAPE '\\'");
                    params.add(Texto.escaparLike(t) + "%");
                }
                case FRASE -> {
                    sql.append(" WHERE ").append(expr).append(" LIKE ? ESCAPE '\\'");
                    params.add("%" + Texto.escaparLike(t) + "%");
                }
            }
        }
        String orde = switch (campo) {
            case AUTOR -> "norm(f.autor), norm(f.titulo)";
            case MATERIA -> "norm(f.materia), norm(f.titulo)";
            case CDU -> "f.cdu, norm(f.titulo)";
            default -> "norm(f.titulo)";
        };
        sql.append(" ORDER BY ").append(orde);
        return Jdbc.query(sql.toString(), FondoDao::mapFondo, params.toArray());
    }

    public Optional<Fondo> porId(long id) {
        return Jdbc.one(SELECT_FONDO + " WHERE f.id = ?", FondoDao::mapFondo, id);
    }

    public long gardar(Fondo f) {
        Sesion.requirirXestion();
        validar(f);
        if (f.id() == 0) {
            return Jdbc.update("""
                            INSERT INTO fondos(titulo, autor, editorial, lugar, ano, isbn, cdu, materia, idioma, tipo, notas)
                            VALUES(?,?,?,?,?,?,?,?,?,?,?)""",
                    f.titulo().trim(), Texto.ouNull(f.autor()), Texto.ouNull(f.editorial()), Texto.ouNull(f.lugar()),
                    f.ano(), Texto.ouNull(f.isbn()), Texto.ouNull(f.cdu()), Texto.ouNull(f.materia()),
                    Texto.ouNull(f.idioma()), f.tipo() == null ? "Libro" : f.tipo(), Texto.ouNull(f.notas()));
        }
        Jdbc.update("""
                        UPDATE fondos SET titulo=?, autor=?, editorial=?, lugar=?, ano=?, isbn=?, cdu=?, materia=?,
                          idioma=?, tipo=?, notas=? WHERE id=?""",
                f.titulo().trim(), Texto.ouNull(f.autor()), Texto.ouNull(f.editorial()), Texto.ouNull(f.lugar()),
                f.ano(), Texto.ouNull(f.isbn()), Texto.ouNull(f.cdu()), Texto.ouNull(f.materia()),
                Texto.ouNull(f.idioma()), f.tipo() == null ? "Libro" : f.tipo(), Texto.ouNull(f.notas()), f.id());
        return f.id();
    }

    public void eliminar(long fondoId) {
        Sesion.requirirXestion();
        Jdbc.update("DELETE FROM fondos WHERE id = ?", fondoId);
    }

    private void validar(Fondo f) {
        if (Texto.baleiro(f.titulo())) {
            throw new DataException(tr("O título é obrigatorio."));
        }
        if (f.ano() != null && (f.ano() < 0 || f.ano() > 9999)) {
            throw new DataException(tr("O ano de publicación non é válido."));
        }
    }

    // ------------------------------------------------------------- exemplares

    public List<Exemplar> exemplares(long fondoId) {
        return Jdbc.query(SELECT_EXEMPLAR + " WHERE e.fondo_id = ? ORDER BY e.rexistro",
                FondoDao::mapExemplar, fondoId);
    }

    public Optional<Exemplar> exemplarPorRexistro(String rexistro) {
        if (Texto.baleiro(rexistro)) {
            return Optional.empty();
        }
        return Jdbc.one(SELECT_EXEMPLAR + " WHERE e.rexistro = ?", FondoDao::mapExemplar, rexistro.trim());
    }

    /** Exemplares dispoñibles (non prestados nin de baixa) que coinciden co texto. */
    public List<Exemplar> exemplaresDisponibles(String filtro) {
        StringBuilder sql = new StringBuilder(SELECT_EXEMPLAR).append("""
                 WHERE e.baixa = 0 AND NOT EXISTS (SELECT 1 FROM emprestimos m
                       WHERE m.exemplar_id = e.id AND m.data_devolucion IS NULL)""");
        List<Object> params = new ArrayList<>();
        for (String p : Texto.palabras(filtro)) {
            sql.append(" AND norm(f.titulo || ' ' || coalesce(f.autor,'') || ' ' || e.rexistro) LIKE ? ESCAPE '\\'");
            params.add("%" + Texto.escaparLike(p) + "%");
        }
        sql.append(" ORDER BY norm(f.titulo), e.rexistro LIMIT 500");
        return Jdbc.query(sql.toString(), FondoDao::mapExemplar, params.toArray());
    }

    /** Seguinte número de rexistro numérico libre. */
    public String seguinteRexistro() {
        long max = Jdbc.one("""
                        SELECT coalesce(max(CAST(rexistro AS INTEGER)), 0) FROM exemplares
                        WHERE rexistro <> '' AND rexistro NOT GLOB '*[^0-9]*'""",
                rs -> rs.getLong(1)).orElse(0L);
        return String.valueOf(max + 1);
    }

    public long engadirExemplar(long fondoId, String rexistro, String signatura, String localizacion) {
        Sesion.requirirXestion();
        if (Texto.baleiro(rexistro)) {
            throw new DataException(tr("O número de rexistro é obrigatorio."));
        }
        return Jdbc.update("INSERT INTO exemplares(fondo_id, rexistro, signatura, localizacion) VALUES(?,?,?,?)",
                fondoId, rexistro.trim(), Texto.ouNull(signatura), Texto.ouNull(localizacion));
    }

    public void actualizarExemplar(long id, String rexistro, String signatura, String localizacion) {
        Sesion.requirirXestion();
        if (Texto.baleiro(rexistro)) {
            throw new DataException(tr("O número de rexistro é obrigatorio."));
        }
        Jdbc.update("UPDATE exemplares SET rexistro=?, signatura=?, localizacion=? WHERE id=?",
                rexistro.trim(), Texto.ouNull(signatura), Texto.ouNull(localizacion), id);
    }

    public void cambiarBaixa(Exemplar e, boolean baixa) {
        Sesion.requirirXestion();
        if (baixa && e.prestado()) {
            throw new DataException(tr("Non se pode dar de baixa un exemplar prestado. Rexistre antes a devolución."));
        }
        Jdbc.update("UPDATE exemplares SET baixa = ? WHERE id = ?", baixa, e.id());
    }

    public void eliminarExemplar(long id) {
        Sesion.requirirXestion();
        Jdbc.update("DELETE FROM exemplares WHERE id = ?", id);
    }

    // ---------------------------------------------------------------- mappers

    static Fondo mapFondo(ResultSet rs) throws SQLException {
        Object ano = rs.getObject("ano");
        return new Fondo(
                rs.getLong("id"),
                rs.getString("titulo"),
                rs.getString("autor"),
                rs.getString("editorial"),
                rs.getString("lugar"),
                ano == null ? null : ((Number) ano).intValue(),
                rs.getString("isbn"),
                rs.getString("cdu"),
                rs.getString("materia"),
                rs.getString("idioma"),
                rs.getString("tipo"),
                rs.getString("notas"),
                rs.getString("data_alta"),
                rs.getInt("n_ex"),
                rs.getInt("n_disp"));
    }

    static Exemplar mapExemplar(ResultSet rs) throws SQLException {
        return new Exemplar(
                rs.getLong("id"),
                rs.getLong("fondo_id"),
                rs.getString("rexistro"),
                rs.getString("signatura"),
                rs.getString("localizacion"),
                rs.getInt("baixa") != 0,
                rs.getInt("prestado") != 0,
                rs.getString("titulo"),
                rs.getString("autor"));
    }
}
