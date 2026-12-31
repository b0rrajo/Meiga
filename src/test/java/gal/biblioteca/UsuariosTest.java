package gal.biblioteca;

import gal.biblioteca.auth.Contrasinal;
import gal.biblioteca.auth.Sesion;
import gal.biblioteca.dao.EmprestimoDao;
import gal.biblioteca.dao.FondoDao;
import gal.biblioteca.dao.LectorDao;
import gal.biblioteca.dao.UsuarioDao;
import gal.biblioteca.db.DataException;
import gal.biblioteca.db.Database;
import gal.biblioteca.db.Jdbc;
import gal.biblioteca.model.Fondo;
import gal.biblioteca.model.Lector;
import gal.biblioteca.model.Usuario;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class UsuariosTest {

    @TempDir
    Path tmp;
    UsuarioDao dao;

    @BeforeEach
    void setUp() {
        Sesion.pechar();
        Database.init(tmp.resolve("u.db"));
        dao = new UsuarioDao();
    }

    @AfterEach
    void tearDown() {
        Sesion.pechar();
    }

    private static char[] c(String s) {
        return s.toCharArray();
    }

    @Test
    void hashDeContrasinais() {
        String h = Contrasinal.hash(c("segredo123"));
        assertTrue(h.startsWith("pbkdf2$"));
        assertNotEquals(h, Contrasinal.hash(c("segredo123")), "o sal debe ser aleatorio");
        assertTrue(Contrasinal.verificar(c("segredo123"), h));
        assertFalse(Contrasinal.verificar(c("segredo124"), h));
        assertFalse(Contrasinal.verificar(c("x"), "lixo"));
        assertNotNull(Contrasinal.validar(c("abc")));
        assertNotNull(Contrasinal.validar(c("soletras")));
        assertNull(Contrasinal.validar(c("letras1")));
    }

    @Test
    void primeiroAdministradorEAutenticacion() {
        assertFalse(dao.haiUsuarios());
        long id = dao.crear("admin", "Marta", Usuario.Rol.ADMIN, c("clave2026"), false);
        assertTrue(dao.haiUsuarios());
        assertTrue(dao.autenticar("admin", c("clave2026")).isPresent());
        assertTrue(dao.autenticar("ADMIN", c("clave2026")).isPresent(), "o usuario non distingue maiúsculas");
        assertTrue(dao.autenticar("admin", c("mala2026")).isEmpty());
        assertTrue(dao.autenticar("ninguen", c("clave2026")).isEmpty());
        assertNotNull(dao.porId(id).orElseThrow().ultimoAcceso());
    }

    @Test
    void permisosERegrasDeAdministracion() {
        long admin = dao.crear("admin", "Marta", Usuario.Rol.ADMIN, c("clave2026"), false);
        Sesion.iniciar(dao.porId(admin).orElseThrow());
        long bib = dao.crear("brais", "Brais", Usuario.Rol.BIBLIOTECA, c("inicial1"), true);
        assertThrows(DataException.class, () -> dao.crear("brais", "Outro", Usuario.Rol.CONSULTA, c("inicial1"), true));

        // Non se pode quedar sen administradores
        Usuario a = dao.porId(admin).orElseThrow();
        assertThrows(DataException.class, () -> dao.actualizar(
                new Usuario(a.id(), a.usuario(), a.nome(), Usuario.Rol.BIBLIOTECA, true, false, null)));
        assertThrows(DataException.class, () -> dao.eliminar(a));

        // Conta desactivada non pode entrar
        Usuario b = dao.porId(bib).orElseThrow();
        assertTrue(b.cambiarContrasinal());
        dao.actualizar(new Usuario(b.id(), b.usuario(), b.nome(), b.rol(), false, true, null));
        assertTrue(dao.autenticar("brais", c("inicial1")).isEmpty());

        // Biblioteca non pode crear usuarios
        Sesion.iniciar(b);
        assertThrows(DataException.class, () -> dao.crear("x12", "X", Usuario.Rol.ADMIN, c("inicial1"), true));
    }

    @Test
    void cambioDeContrasinal() {
        long id = dao.crear("admin", "Marta", Usuario.Rol.ADMIN, c("clave2026"), true);
        assertThrows(DataException.class, () -> dao.cambiarContrasinal(id, c("mala2026"), c("nova2026")));
        assertThrows(DataException.class, () -> dao.cambiarContrasinal(id, c("clave2026"), c("clave2026")));
        dao.cambiarContrasinal(id, c("clave2026"), c("nova2026"));
        assertTrue(dao.autenticar("admin", c("nova2026")).isPresent());
        assertFalse(dao.porId(id).orElseThrow().cambiarContrasinal());
    }

    @Test
    void emprestimosRexistranQuenOsFai() {
        long admin = dao.crear("admin", "Marta", Usuario.Rol.ADMIN, c("clave2026"), false);
        FondoDao fondos = new FondoDao();
        LectorDao lectores = new LectorDao();
        long f = fondos.gardar(new Fondo(0, "Libro", null, null, null, null, null, null, null, null, "Libro",
                null, null, 0, 0));
        fondos.engadirExemplar(f, "1", null, null);
        lectores.gardar(new Lector(0, "1", "Ana", null, "Alumnado", null, null, null, null, null, false, null, 0));

        Sesion.iniciar(dao.porId(admin).orElseThrow());
        EmprestimoDao emp = new EmprestimoDao();
        emp.prestar("1", "1", false);
        long rexistrado = Jdbc.one("SELECT usuario_id FROM emprestimos", rs -> rs.getLong(1)).orElseThrow();
        assertEquals(admin, rexistrado);

        // A consulta pública non pode prestar
        Sesion.iniciar(Usuario.CONSULTA_PUBLICA);
        assertThrows(DataException.class, () -> emp.devolver("1"));
    }
}
