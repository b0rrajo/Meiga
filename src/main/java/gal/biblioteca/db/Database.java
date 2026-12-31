package gal.biblioteca.db;

import static gal.biblioteca.i18n.I18n.tr;

import gal.biblioteca.util.Texto;
import org.sqlite.Function;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Acceso á base de datos SQLite. Ábrese unha conexión por operación
 * (SQLite é local e lixeiro), o que simplifica copias e restauracións.
 */
public final class Database {

    private static Path dbPath;

    private Database() {
    }

    public static Path defaultPath() {
        String custom = System.getProperty("meiga.db");
        if (custom != null && !custom.isBlank()) {
            return Path.of(custom);
        }
        return Path.of(System.getProperty("user.home"), "Meiga", "meiga.db");
    }

    public static synchronized void init(Path path) {
        try {
            dbPath = path.toAbsolutePath();
            if (dbPath.getParent() != null) {
                Files.createDirectories(dbPath.getParent());
            }
            try (Connection c = connect()) {
                Schema.create(c);
            }
        } catch (IOException | SQLException e) {
            throw new DataException(tr("Non se puido abrir a base de datos: {0}", path), e);
        }
    }

    public static Path getPath() {
        return dbPath;
    }

    public static Connection connect() throws SQLException {
        if (dbPath == null) {
            throw new IllegalStateException("Base de datos non inicializada");
        }
        Connection c = DriverManager.getConnection("jdbc:sqlite:" + dbPath);
        try (Statement s = c.createStatement()) {
            s.execute("PRAGMA foreign_keys = ON");
            s.execute("PRAGMA busy_timeout = 5000");
        }
        // norm(texto): minúsculas e sen acentos, para buscas "á galega"
        Function.create(c, "norm", new Function() {
            @Override
            protected void xFunc() throws SQLException {
                String v = value_text(0);
                result(v == null ? null : Texto.normalizar(v));
            }
        }, 1, Function.FLAG_DETERMINISTIC);
        return c;
    }

    /** Copia de seguridade consistente mediante VACUUM INTO. */
    public static void backup(Path destino) {
        try {
            Files.deleteIfExists(destino);
            try (Connection c = connect();
                 PreparedStatement ps = c.prepareStatement("VACUUM INTO ?")) {
                ps.setString(1, destino.toAbsolutePath().toString());
                ps.execute();
            }
        } catch (IOException | SQLException e) {
            throw new DataException(tr("Erro facendo a copia de seguridade"), e);
        }
    }

    /** Substitúe a base de datos actual por unha copia, gardando antes a actual. */
    public static synchronized void restore(Path orixe) {
        try {
            // Comprobar que a copia é unha base de datos válida desta aplicación
            try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + orixe.toAbsolutePath());
                 Statement s = c.createStatement()) {
                s.executeQuery("SELECT count(*) FROM fondos").close();
            }
            Path previa = dbPath.resolveSibling(dbPath.getFileName() + ".antes-de-restaurar");
            Files.copy(dbPath, previa, StandardCopyOption.REPLACE_EXISTING);
            Files.copy(orixe, dbPath, StandardCopyOption.REPLACE_EXISTING);
            init(dbPath);
        } catch (IOException | SQLException e) {
            throw new DataException(tr("O ficheiro non é unha copia válida de Meiga"), e);
        }
    }
}
