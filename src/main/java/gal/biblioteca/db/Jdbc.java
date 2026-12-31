package gal.biblioteca.db;

import static gal.biblioteca.i18n.I18n.tr;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Pequeno axudante JDBC para evitar código repetitivo nos DAO. */
public final class Jdbc {

    @FunctionalInterface
    public interface RowMapper<T> {
        T map(ResultSet rs) throws SQLException;
    }

    @FunctionalInterface
    public interface TxWork<T> {
        T run(Connection c) throws SQLException;
    }

    private Jdbc() {
    }

    public static <T> List<T> query(String sql, RowMapper<T> mapper, Object... params) {
        try (Connection c = Database.connect()) {
            return query(c, sql, mapper, params);
        } catch (SQLException e) {
            throw new DataException(tr("Erro consultando a base de datos: {0}", e.getMessage()), e);
        }
    }

    public static <T> List<T> query(Connection c, String sql, RowMapper<T> mapper, Object... params)
            throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                List<T> out = new ArrayList<>();
                while (rs.next()) {
                    out.add(mapper.map(rs));
                }
                return out;
            }
        }
    }

    public static <T> Optional<T> one(String sql, RowMapper<T> mapper, Object... params) {
        List<T> l = query(sql, mapper, params);
        return l.isEmpty() ? Optional.empty() : Optional.of(l.get(0));
    }

    public static <T> Optional<T> one(Connection c, String sql, RowMapper<T> mapper, Object... params)
            throws SQLException {
        List<T> l = query(c, sql, mapper, params);
        return l.isEmpty() ? Optional.empty() : Optional.of(l.get(0));
    }

    /** Executa INSERT/UPDATE/DELETE. Devolve a clave xerada (INSERT) ou o número de filas. */
    public static long update(String sql, Object... params) {
        try (Connection c = Database.connect()) {
            return update(c, sql, params);
        } catch (SQLException e) {
            throw traducir(e);
        }
    }

    public static long update(Connection c, String sql, Object... params) throws SQLException {
        boolean insert = sql.stripLeading().regionMatches(true, 0, "INSERT", 0, 6);
        try (PreparedStatement ps = insert
                ? c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)
                : c.prepareStatement(sql)) {
            bind(ps, params);
            int n = ps.executeUpdate();
            if (insert) {
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        return keys.getLong(1);
                    }
                }
            }
            return n;
        }
    }

    public static <T> T tx(TxWork<T> work) {
        try (Connection c = Database.connect()) {
            c.setAutoCommit(false);
            try {
                T r = work.run(c);
                c.commit();
                return r;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw traducir(e);
        }
    }

    private static void bind(PreparedStatement ps, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object p = params[i];
            if (p == null) {
                ps.setNull(i + 1, Types.NULL);
            } else if (p instanceof Boolean b) {
                ps.setInt(i + 1, b ? 1 : 0);
            } else if (p instanceof java.time.LocalDate d) {
                ps.setString(i + 1, d.toString());
            } else {
                ps.setObject(i + 1, p);
            }
        }
    }

    private static DataException traducir(SQLException e) {
        String m = e.getMessage() == null ? "" : e.getMessage();
        if (m.contains("UNIQUE constraint failed: exemplares.rexistro")) {
            return new DataException(tr("Xa existe un exemplar con ese número de rexistro."), e);
        }
        if (m.contains("UNIQUE constraint failed: lectores.numero")) {
            return new DataException(tr("Xa existe un lector con ese número."), e);
        }
        if (m.contains("ux_emp_aberto") || m.contains("UNIQUE constraint failed: emprestimos.exemplar_id")) {
            return new DataException(tr("Ese exemplar xa está prestado."), e);
        }
        if (m.contains("FOREIGN KEY constraint failed")) {
            return new DataException(tr("Non se pode eliminar: hai empréstimos rexistrados que dependen deste rexistro."), e);
        }
        return new DataException(tr("Erro na base de datos: {0}", m), e);
    }
}
