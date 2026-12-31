package gal.biblioteca;

import gal.biblioteca.dao.ConfigDao;
import gal.biblioteca.dao.EmprestimoDao;
import gal.biblioteca.dao.FondoDao;
import gal.biblioteca.dao.LectorDao;
import gal.biblioteca.dao.ReportDao;
import gal.biblioteca.db.Database;
import gal.biblioteca.model.Fondo;
import gal.biblioteca.model.Lector;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ModuloEscolarTest {

    @TempDir
    Path tmp;

    @org.junit.jupiter.api.BeforeEach
    void galego() {
        gal.biblioteca.i18n.I18n.establecer(gal.biblioteca.i18n.Idioma.GL);
    }

    @org.junit.jupiter.api.AfterEach
    void restaurar() {
        gal.biblioteca.i18n.I18n.establecer(gal.biblioteca.i18n.Idioma.POR_DEFECTO);
    }

    @Test
    void activadoPorDefectoEConfigurable() {
        Database.init(tmp.resolve("m.db"));
        ConfigDao config = new ConfigDao();
        assertTrue(config.moduloEscolar(), "as bases de datos existentes seguen sendo escolares");
        assertEquals("Biblioteca escolar", config.nomeBiblioteca());
        config.setModuloEscolar(false);
        assertFalse(config.moduloEscolar());
        assertEquals("Biblioteca", config.nomeBiblioteca());
        assertEquals("Xestión de bibliotecas", config.lema());
        assertArrayEquals(Lector.TIPOS_XERAL, Lector.tipos(false));
    }

    @Test
    void informesSenCurso() {
        Database.init(tmp.resolve("r.db"));
        FondoDao fondos = new FondoDao();
        LectorDao lectores = new LectorDao();
        long f = fondos.gardar(new Fondo(0, "Libro", null, null, null, null, null, null, null, null, "Libro",
                null, null, 0, 0));
        fondos.engadirExemplar(f, "1", null, null);
        lectores.gardar(new Lector(0, "1", "Ana", "López", "Adulto", null, null, null, null, null, false, null, 0));
        new EmprestimoDao().prestar("1", "1", false);

        ReportDao rep = new ReportDao();
        assertFalse(ReportDao.tipos(false).contains(ReportDao.Tipo.POR_CURSO));
        assertTrue(ReportDao.tipos(true).contains(ReportDao.Tipo.POR_CURSO));

        ReportDao.Informe con = rep.xerar(ReportDao.Tipo.ACTIVOS, null, null, true);
        ReportDao.Informe sen = rep.xerar(ReportDao.Tipo.ACTIVOS, null, null, false);
        assertTrue(con.cabeceiras().contains("Curso"));
        assertFalse(sen.cabeceiras().contains("Curso"));
        assertEquals(con.cabeceiras().size() - 1, sen.cabeceiras().size());
        assertEquals(sen.cabeceiras().size(), sen.filas().get(0).size());
        assertEquals("López, Ana", sen.filas().get(0).get(1));
    }
}
