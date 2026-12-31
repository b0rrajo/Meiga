package gal.biblioteca.dao;

import static gal.biblioteca.i18n.I18n.tr;

import gal.biblioteca.auth.Sesion;
import gal.biblioteca.db.DataException;
import gal.biblioteca.db.Jdbc;
import gal.biblioteca.model.Emprestimo;
import gal.biblioteca.model.Exemplar;
import gal.biblioteca.model.Lector;
import gal.biblioteca.util.Texto;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Empréstimos, devolucións e renovacións. */
public class EmprestimoDao {

    private static final String SELECT = """
            SELECT m.*, e.rexistro, f.titulo, l.numero AS l_numero,
              CASE WHEN l.apelidos IS NULL OR l.apelidos = '' THEN l.nome ELSE l.apelidos || ', ' || l.nome END AS l_nome,
              trim(coalesce(l.curso,'') || ' ' || coalesce(l.grupo,'')) AS l_curso
            FROM emprestimos m
              JOIN exemplares e ON e.id = m.exemplar_id
              JOIN fondos f ON f.id = e.fondo_id
              JOIN lectores l ON l.id = m.lector_id
            """;

    private final ConfigDao config;
    private final FondoDao fondos;
    private final LectorDao lectores;

    public EmprestimoDao() {
        this(new ConfigDao(), new FondoDao(), new LectorDao());
    }

    public EmprestimoDao(ConfigDao config, FondoDao fondos, LectorDao lectores) {
        this.config = config;
        this.fondos = fondos;
        this.lectores = lectores;
    }

    /**
     * Presta un exemplar a un lector aplicando as regras da biblioteca.
     *
     * @param forzar se é true ignórase o límite de empréstimos e os atrasos
     */
    public Emprestimo prestar(String numeroLector, String rexistro, boolean forzar) {
        Sesion.requirirXestion();
        Lector l = lectores.porNumero(numeroLector)
                .orElseThrow(() -> new DataException(tr("Non existe ningún lector co número {0}", numeroLector)));
        Exemplar e = fondos.exemplarPorRexistro(rexistro)
                .orElseThrow(() -> new DataException(tr("Non existe ningún exemplar co rexistro {0}", rexistro)));
        if (l.baixa()) {
            throw new DataException(tr("O lector {0} está de baixa.", l.nomeCompleto()));
        }
        if (e.baixa()) {
            throw new DataException(tr("O exemplar {0} está de baixa.", e.rexistro()));
        }
        if (e.prestado()) {
            throw new DataException(tr("O exemplar {0} xa está prestado.", e.rexistro()));
        }
        if (!forzar) {
            int max = config.maxEmprestimos();
            if (l.emprestimosActivos() >= max) {
                throw new LimiteException(tr("{0} xa ten {1} empréstimo(s) (máximo {2}).", l.nomeCompleto(), l.emprestimosActivos(), max));
            }
            long vencidos = activosDoLector(l.id()).stream().filter(Emprestimo::vencido).count();
            if (vencidos > 0) {
                throw new LimiteException(tr("{0} ten {1} empréstimo(s) fóra de prazo.", l.nomeCompleto(), vencidos));
            }
        }
        LocalDate hoxe = LocalDate.now();
        LocalDate prevista = hoxe.plusDays(config.diasEmprestimo());
        long id = Jdbc.update(
                "INSERT INTO emprestimos(exemplar_id, lector_id, data_emprestimo, data_prevista, usuario_id) "
                        + "VALUES(?,?,?,?,?)",
                e.id(), l.id(), hoxe, prevista, Sesion.idUsuario());
        return porId(id);
    }

    /** Rexistra a devolución dun exemplar polo seu número de rexistro. */
    public Emprestimo devolver(String rexistro) {
        Sesion.requirirXestion();
        Emprestimo m = abertoDoExemplar(rexistro)
                .orElseThrow(() -> new DataException(tr("O exemplar {0} non consta como prestado.", rexistro)));
        Jdbc.update("UPDATE emprestimos SET data_devolucion = ?, usuario_devolucion_id = ? WHERE id = ?",
                LocalDate.now(), Sesion.idUsuario(), m.id());
        return porId(m.id());
    }

    public Emprestimo renovar(long emprestimoId) {
        Sesion.requirirXestion();
        Emprestimo m = porId(emprestimoId);
        if (!m.aberto()) {
            throw new DataException(tr("Ese empréstimo xa está devolto."));
        }
        int max = config.maxRenovacions();
        if (m.renovacions() >= max) {
            throw new DataException(tr("Acadouse o máximo de renovacións ({0}).", max));
        }
        LocalDate base = m.dataPrevista().isAfter(LocalDate.now()) ? m.dataPrevista() : LocalDate.now();
        Jdbc.update("UPDATE emprestimos SET data_prevista = ?, renovacions = renovacions + 1 WHERE id = ?",
                base.plusDays(config.diasEmprestimo()), emprestimoId);
        return porId(emprestimoId);
    }

    public Emprestimo porId(long id) {
        return Jdbc.one(SELECT + " WHERE m.id = ?", EmprestimoDao::map, id)
                .orElseThrow(() -> new DataException(tr("Empréstimo non atopado")));
    }

    public java.util.Optional<Emprestimo> abertoDoExemplar(String rexistro) {
        if (Texto.baleiro(rexistro)) {
            return java.util.Optional.empty();
        }
        return Jdbc.one(SELECT + " WHERE e.rexistro = ? AND m.data_devolucion IS NULL",
                EmprestimoDao::map, rexistro.trim());
    }

    public List<Emprestimo> activosDoLector(long lectorId) {
        return Jdbc.query(SELECT + " WHERE m.lector_id = ? AND m.data_devolucion IS NULL ORDER BY m.data_prevista",
                EmprestimoDao::map, lectorId);
    }

    public List<Emprestimo> historialDoLector(long lectorId) {
        return Jdbc.query(SELECT + " WHERE m.lector_id = ? ORDER BY m.data_emprestimo DESC, m.id DESC",
                EmprestimoDao::map, lectorId);
    }

    public List<Emprestimo> historialDoFondo(long fondoId) {
        return Jdbc.query(SELECT + " WHERE e.fondo_id = ? ORDER BY m.data_emprestimo DESC, m.id DESC",
                EmprestimoDao::map, fondoId);
    }

    public List<Emprestimo> activos(String filtro, boolean soVencidos) {
        StringBuilder sql = new StringBuilder(SELECT).append(" WHERE m.data_devolucion IS NULL");
        List<Object> params = new ArrayList<>();
        if (soVencidos) {
            sql.append(" AND m.data_prevista < ?");
            params.add(LocalDate.now());
        }
        for (String p : Texto.palabras(filtro)) {
            sql.append(" AND norm(f.titulo || ' ' || e.rexistro || ' ' || l.numero || ' ' || l.nome || ' ' || ")
                    .append("coalesce(l.apelidos,'') || ' ' || coalesce(l.curso,'') || ' ' || coalesce(l.grupo,'')) ")
                    .append("LIKE ? ESCAPE '\\'");
            params.add("%" + Texto.escaparLike(p) + "%");
        }
        sql.append(" ORDER BY m.data_prevista, l_nome");
        return Jdbc.query(sql.toString(), EmprestimoDao::map, params.toArray());
    }

    static Emprestimo map(ResultSet rs) throws SQLException {
        String dev = rs.getString("data_devolucion");
        return new Emprestimo(
                rs.getLong("id"),
                rs.getLong("exemplar_id"),
                rs.getString("rexistro"),
                rs.getString("titulo"),
                rs.getLong("lector_id"),
                rs.getString("l_numero"),
                rs.getString("l_nome"),
                rs.getString("l_curso"),
                LocalDate.parse(rs.getString("data_emprestimo")),
                LocalDate.parse(rs.getString("data_prevista")),
                dev == null ? null : LocalDate.parse(dev),
                rs.getInt("renovacions"));
    }

    /** Regra superable (límite de empréstimos, atrasos): a interface pode ofrecer forzar. */
    public static class LimiteException extends DataException {
        public LimiteException(String message) {
            super(message);
        }
    }
}
