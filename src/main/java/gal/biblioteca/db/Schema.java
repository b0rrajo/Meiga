package gal.biblioteca.db;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/** Esquema da base de datos e migracións por versión (PRAGMA user_version). */
final class Schema {

    static final int VERSION = 2;

    private Schema() {
    }

    static void create(Connection c) throws SQLException {
        int version;
        try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery("PRAGMA user_version")) {
            version = rs.next() ? rs.getInt(1) : 0;
        }
        if (version >= VERSION) {
            return;
        }
        boolean auto = c.getAutoCommit();
        c.setAutoCommit(false);
        try (Statement s = c.createStatement()) {
            if (version < 1) {
                s.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS fondos (
                            id          INTEGER PRIMARY KEY AUTOINCREMENT,
                            titulo      TEXT NOT NULL,
                            autor       TEXT,
                            editorial   TEXT,
                            lugar       TEXT,
                            ano         INTEGER,
                            isbn        TEXT,
                            cdu         TEXT,
                            materia     TEXT,
                            idioma      TEXT,
                            tipo        TEXT NOT NULL DEFAULT 'Libro',
                            notas       TEXT,
                            data_alta   TEXT NOT NULL DEFAULT (date('now','localtime'))
                        )""");
                s.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS exemplares (
                            id           INTEGER PRIMARY KEY AUTOINCREMENT,
                            fondo_id     INTEGER NOT NULL REFERENCES fondos(id) ON DELETE CASCADE,
                            rexistro     TEXT NOT NULL UNIQUE,
                            signatura    TEXT,
                            localizacion TEXT,
                            baixa        INTEGER NOT NULL DEFAULT 0,
                            data_alta    TEXT NOT NULL DEFAULT (date('now','localtime'))
                        )""");
                s.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS lectores (
                            id        INTEGER PRIMARY KEY AUTOINCREMENT,
                            numero    TEXT NOT NULL UNIQUE,
                            nome      TEXT NOT NULL,
                            apelidos  TEXT,
                            tipo      TEXT NOT NULL DEFAULT 'Alumnado',
                            curso     TEXT,
                            grupo     TEXT,
                            email     TEXT,
                            telefono  TEXT,
                            notas     TEXT,
                            baixa     INTEGER NOT NULL DEFAULT 0,
                            data_alta TEXT NOT NULL DEFAULT (date('now','localtime'))
                        )""");
                s.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS emprestimos (
                            id              INTEGER PRIMARY KEY AUTOINCREMENT,
                            exemplar_id     INTEGER NOT NULL REFERENCES exemplares(id) ON DELETE RESTRICT,
                            lector_id       INTEGER NOT NULL REFERENCES lectores(id) ON DELETE RESTRICT,
                            data_emprestimo TEXT NOT NULL,
                            data_prevista   TEXT NOT NULL,
                            data_devolucion TEXT,
                            renovacions     INTEGER NOT NULL DEFAULT 0
                        )""");
                s.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS config (
                            clave TEXT PRIMARY KEY,
                            valor TEXT
                        )""");
                s.executeUpdate("CREATE INDEX IF NOT EXISTS ix_exemplares_fondo ON exemplares(fondo_id)");
                s.executeUpdate("CREATE INDEX IF NOT EXISTS ix_emp_exemplar ON emprestimos(exemplar_id)");
                s.executeUpdate("CREATE INDEX IF NOT EXISTS ix_emp_lector ON emprestimos(lector_id)");
                // Un exemplar só pode ter un empréstimo aberto
                s.executeUpdate("""
                        CREATE UNIQUE INDEX IF NOT EXISTS ux_emp_aberto
                        ON emprestimos(exemplar_id) WHERE data_devolucion IS NULL""");
            }
            if (version < 2) {
                // v2: usuarios e rexistro de quen fai cada empréstimo
                s.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS usuarios (
                            id             INTEGER PRIMARY KEY AUTOINCREMENT,
                            usuario        TEXT NOT NULL UNIQUE COLLATE NOCASE,
                            nome           TEXT NOT NULL,
                            rol            TEXT NOT NULL CHECK (rol IN ('ADMIN','BIBLIOTECA','CONSULTA')),
                            contrasinal    TEXT NOT NULL,
                            activo         INTEGER NOT NULL DEFAULT 1,
                            cambiar_contrasinal INTEGER NOT NULL DEFAULT 0,
                            ultimo_acceso  TEXT,
                            data_alta      TEXT NOT NULL DEFAULT (datetime('now','localtime'))
                        )""");
                s.executeUpdate("ALTER TABLE emprestimos ADD COLUMN usuario_id INTEGER "
                        + "REFERENCES usuarios(id) ON DELETE SET NULL");
                s.executeUpdate("ALTER TABLE emprestimos ADD COLUMN usuario_devolucion_id INTEGER "
                        + "REFERENCES usuarios(id) ON DELETE SET NULL");
            }
            s.executeUpdate("PRAGMA user_version = " + VERSION);
            c.commit();
        } catch (SQLException e) {
            c.rollback();
            throw e;
        } finally {
            c.setAutoCommit(auto);
        }
    }
}
