package gal.biblioteca.dao;

import static gal.biblioteca.i18n.I18n.tr;

import gal.biblioteca.auth.Sesion;
import gal.biblioteca.db.DataException;
import gal.biblioteca.db.Jdbc;
import gal.biblioteca.model.Lector;
import gal.biblioteca.util.Texto;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class LectorDao {

    private static final String SELECT = """
            SELECT l.*,
              (SELECT count(*) FROM emprestimos m WHERE m.lector_id = l.id AND m.data_devolucion IS NULL) AS activos
            FROM lectores l
            """;

    public List<Lector> listar(String filtro, boolean incluirBaixas) {
        StringBuilder sql = new StringBuilder(SELECT).append(" WHERE 1=1");
        List<Object> params = new ArrayList<>();
        if (!incluirBaixas) {
            sql.append(" AND l.baixa = 0");
        }
        for (String p : Texto.palabras(filtro)) {
            sql.append(" AND norm(l.numero || ' ' || l.nome || ' ' || coalesce(l.apelidos,'') || ' ' || ")
                    .append("coalesce(l.curso,'') || ' ' || coalesce(l.grupo,'')) LIKE ? ESCAPE '\\'");
            params.add("%" + Texto.escaparLike(p) + "%");
        }
        sql.append(" ORDER BY norm(l.apelidos), norm(l.nome)");
        return Jdbc.query(sql.toString(), LectorDao::map, params.toArray());
    }

    public Optional<Lector> porNumero(String numero) {
        if (Texto.baleiro(numero)) {
            return Optional.empty();
        }
        return Jdbc.one(SELECT + " WHERE l.numero = ?", LectorDao::map, numero.trim());
    }

    public Optional<Lector> porId(long id) {
        return Jdbc.one(SELECT + " WHERE l.id = ?", LectorDao::map, id);
    }

    public String seguinteNumero() {
        long max = Jdbc.one("""
                        SELECT coalesce(max(CAST(numero AS INTEGER)), 0) FROM lectores
                        WHERE numero <> '' AND numero NOT GLOB '*[^0-9]*'""",
                rs -> rs.getLong(1)).orElse(0L);
        return String.valueOf(max + 1);
    }

    public long gardar(Lector l) {
        Sesion.requirirXestion();
        if (Texto.baleiro(l.numero())) {
            throw new DataException(tr("O número de lector é obrigatorio."));
        }
        if (Texto.baleiro(l.nome())) {
            throw new DataException(tr("O nome é obrigatorio."));
        }
        Object[] campos = {
                l.numero().trim(), l.nome().trim(), Texto.ouNull(l.apelidos()), Texto.baleiro(l.tipo()) ? "Outro" : l.tipo().trim(),
                Texto.ouNull(l.curso()), Texto.ouNull(l.grupo()), Texto.ouNull(l.email()), Texto.ouNull(l.telefono()),
                Texto.ouNull(l.notas()), l.baixa()};
        if (l.id() == 0) {
            return Jdbc.update("""
                    INSERT INTO lectores(numero, nome, apelidos, tipo, curso, grupo, email, telefono, notas, baixa)
                    VALUES(?,?,?,?,?,?,?,?,?,?)""", campos);
        }
        if (l.baixa() && l.emprestimosActivos() > 0) {
            throw new DataException(tr("Non se pode dar de baixa un lector con empréstimos pendentes."));
        }
        Object[] conId = java.util.Arrays.copyOf(campos, campos.length + 1);
        conId[campos.length] = l.id();
        Jdbc.update("""
                UPDATE lectores SET numero=?, nome=?, apelidos=?, tipo=?, curso=?, grupo=?, email=?, telefono=?,
                  notas=?, baixa=? WHERE id=?""", conId);
        return l.id();
    }

    public void eliminar(Lector l) {
        Sesion.requirirXestion();
        if (l.emprestimosActivos() > 0) {
            throw new DataException(tr("Este lector ten empréstimos pendentes de devolver."));
        }
        Jdbc.update("DELETE FROM lectores WHERE id = ?", l.id());
    }

    /** Promoción de curso: cambia o curso de todos os lectores dun curso a outro. */
    public int cambiarCurso(String de, String a) {
        Sesion.requirirXestion();
        return (int) Jdbc.update("UPDATE lectores SET curso = ? WHERE curso = ?", Texto.ouNull(a), de);
    }

    public List<String> cursos() {
        return Jdbc.query("SELECT DISTINCT curso FROM lectores WHERE curso IS NOT NULL ORDER BY curso",
                rs -> rs.getString(1));
    }

    static Lector map(ResultSet rs) throws SQLException {
        return new Lector(
                rs.getLong("id"),
                rs.getString("numero"),
                rs.getString("nome"),
                rs.getString("apelidos"),
                rs.getString("tipo"),
                rs.getString("curso"),
                rs.getString("grupo"),
                rs.getString("email"),
                rs.getString("telefono"),
                rs.getString("notas"),
                rs.getInt("baixa") != 0,
                rs.getString("data_alta"),
                rs.getInt("activos"));
    }
}
