package gal.biblioteca.dao;

import static gal.biblioteca.i18n.I18n.tr;

import gal.biblioteca.auth.Contrasinal;
import gal.biblioteca.auth.Sesion;
import gal.biblioteca.db.DataException;
import gal.biblioteca.db.Jdbc;
import gal.biblioteca.model.Usuario;
import gal.biblioteca.util.Texto;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/** Usuarios do programa e autenticación. */
public class UsuarioDao {

    private static final String SELECT =
            "SELECT id, usuario, nome, rol, activo, cambiar_contrasinal, ultimo_acceso FROM usuarios";
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** Contrasinal dun hash ficticio para igualar o tempo de resposta cando o usuario non existe. */
    private static final String HASH_FICTICIO = Contrasinal.hash("non-existe-0".toCharArray());

    public boolean haiUsuarios() {
        return contar() > 0;
    }

    public int contar() {
        return Jdbc.one("SELECT count(*) FROM usuarios", rs -> rs.getInt(1)).orElse(0);
    }

    /**
     * Comproba usuario e contrasinal. Devolve o usuario se son correctos e está activo.
     * Non indica se o fallo foi polo usuario ou polo contrasinal.
     */
    public Optional<Usuario> autenticar(String usuario, char[] contrasinal) {
        if (Texto.baleiro(usuario) || contrasinal == null) {
            return Optional.empty();
        }
        Optional<String[]> fila = Jdbc.one(
                "SELECT id, contrasinal, activo FROM usuarios WHERE usuario = ?",
                rs -> new String[]{rs.getString(1), rs.getString(2), rs.getString(3)}, usuario.trim());
        if (fila.isEmpty()) {
            Contrasinal.verificar(contrasinal, HASH_FICTICIO);
            return Optional.empty();
        }
        String[] f = fila.get();
        if (!Contrasinal.verificar(contrasinal, f[1]) || !"1".equals(f[2])) {
            return Optional.empty();
        }
        long id = Long.parseLong(f[0]);
        Jdbc.update("UPDATE usuarios SET ultimo_acceso = ? WHERE id = ?", LocalDateTime.now().format(TS), id);
        return porId(id);
    }

    public Optional<Usuario> porId(long id) {
        return Jdbc.one(SELECT + " WHERE id = ?", UsuarioDao::map, id);
    }

    public List<Usuario> listar() {
        return Jdbc.query(SELECT + " ORDER BY usuario", UsuarioDao::map);
    }

    /** Crea un usuario. Sen sesión só se permite cando aínda non hai ningún (primeiro administrador). */
    public long crear(String usuario, String nome, Usuario.Rol rol, char[] contrasinal, boolean cambiarAoEntrar) {
        if (haiUsuarios()) {
            Sesion.requirirAdmin();
        }
        validarUsuario(usuario, nome);
        String erro = Contrasinal.validar(contrasinal);
        if (erro != null) {
            throw new DataException(erro);
        }
        try {
            return Jdbc.update("""
                            INSERT INTO usuarios(usuario, nome, rol, contrasinal, cambiar_contrasinal)
                            VALUES(?,?,?,?,?)""",
                    usuario.trim(), nome.trim(), rol.name(), Contrasinal.hash(contrasinal), cambiarAoEntrar);
        } catch (DataException e) {
            if (e.getMessage().contains("UNIQUE")) {
                throw new DataException(tr("Xa existe o usuario «{0}».", usuario.trim()), e);
            }
            throw e;
        }
    }

    public void actualizar(Usuario u) {
        Sesion.requirirAdmin();
        validarUsuario(u.usuario(), u.nome());
        Usuario anterior = porId(u.id()).orElseThrow(() -> new DataException(tr("Usuario non atopado")));
        boolean deixaDeSerAdmin = anterior.rol() == Usuario.Rol.ADMIN && anterior.activo()
                && (u.rol() != Usuario.Rol.ADMIN || !u.activo());
        if (deixaDeSerAdmin && adminsActivos() <= 1) {
            throw new DataException(tr("Debe quedar polo menos un administrador activo."));
        }
        try {
            Jdbc.update("UPDATE usuarios SET usuario=?, nome=?, rol=?, activo=? WHERE id=?",
                    u.usuario().trim(), u.nome().trim(), u.rol().name(), u.activo(), u.id());
        } catch (DataException e) {
            if (e.getMessage().contains("UNIQUE")) {
                throw new DataException(tr("Xa existe o usuario «{0}».", u.usuario().trim()), e);
            }
            throw e;
        }
    }

    /** Cambio do propio contrasinal: require o actual. */
    public void cambiarContrasinal(long id, char[] actual, char[] novo) {
        String gardado = Jdbc.one("SELECT contrasinal FROM usuarios WHERE id = ?", rs -> rs.getString(1), id)
                .orElseThrow(() -> new DataException(tr("Usuario non atopado")));
        if (!Contrasinal.verificar(actual, gardado)) {
            throw new DataException(tr("O contrasinal actual non é correcto."));
        }
        if (java.util.Arrays.equals(actual, novo)) {
            throw new DataException(tr("O novo contrasinal debe ser distinto do actual."));
        }
        gardarContrasinal(id, novo, false);
    }

    /** Restablecemento por administración: o usuario terá que cambialo ao entrar. */
    public void restablecerContrasinal(long id, char[] novo) {
        Sesion.requirirAdmin();
        gardarContrasinal(id, novo, true);
    }

    private void gardarContrasinal(long id, char[] novo, boolean cambiarAoEntrar) {
        String erro = Contrasinal.validar(novo);
        if (erro != null) {
            throw new DataException(erro);
        }
        Jdbc.update("UPDATE usuarios SET contrasinal = ?, cambiar_contrasinal = ? WHERE id = ?",
                Contrasinal.hash(novo), cambiarAoEntrar, id);
    }

    public void eliminar(Usuario u) {
        Sesion.requirirAdmin();
        Usuario actual = Sesion.actual();
        if (actual != null && actual.id() == u.id()) {
            throw new DataException(tr("Non pode eliminar o seu propio usuario."));
        }
        if (u.rol() == Usuario.Rol.ADMIN && u.activo() && adminsActivos() <= 1) {
            throw new DataException(tr("Debe quedar polo menos un administrador activo."));
        }
        Jdbc.update("DELETE FROM usuarios WHERE id = ?", u.id());
    }

    private int adminsActivos() {
        return Jdbc.one("SELECT count(*) FROM usuarios WHERE rol = 'ADMIN' AND activo = 1", rs -> rs.getInt(1))
                .orElse(0);
    }

    private static void validarUsuario(String usuario, String nome) {
        if (Texto.baleiro(usuario) || !usuario.trim().matches("[A-Za-z0-9._-]{3,32}")) {
            throw new DataException(tr("O nome de usuario debe ter entre 3 e 32 caracteres (letras sen acentos, números, punto, guión ou guión baixo)."));
        }
        if (Texto.baleiro(nome)) {
            throw new DataException(tr("O nome é obrigatorio."));
        }
    }

    static Usuario map(ResultSet rs) throws SQLException {
        return new Usuario(
                rs.getLong("id"),
                rs.getString("usuario"),
                rs.getString("nome"),
                Usuario.Rol.valueOf(rs.getString("rol")),
                rs.getInt("activo") != 0,
                rs.getInt("cambiar_contrasinal") != 0,
                rs.getString("ultimo_acceso"));
    }
}
