package gal.biblioteca;

import gal.biblioteca.dao.ConfigDao;
import gal.biblioteca.dao.EmprestimoDao;
import gal.biblioteca.dao.FondoDao;
import gal.biblioteca.dao.LectorDao;
import gal.biblioteca.dao.ReportDao;
import gal.biblioteca.db.DataException;
import gal.biblioteca.db.Database;
import gal.biblioteca.model.Emprestimo;
import gal.biblioteca.model.Fondo;
import gal.biblioteca.model.Lector;
import gal.biblioteca.util.Csv;
import gal.biblioteca.util.Texto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BibliotecaTest {

    @TempDir
    Path tmp;

    FondoDao fondos;
    LectorDao lectores;
    ConfigDao config;
    EmprestimoDao emprestimos;

    @BeforeEach
    void setUp() {
        Database.init(tmp.resolve("test.db"));
        fondos = new FondoDao();
        lectores = new LectorDao();
        config = new ConfigDao();
        emprestimos = new EmprestimoDao(config, fondos, lectores);
    }

    private long fondo(String titulo, String autor, String materia) {
        return fondos.gardar(new Fondo(0, titulo, autor, "Galaxia", "Vigo", 2001, "978-84-8288-000-1",
                "821.134.4-3", materia, "Galego", "Libro", null, null, 0, 0));
    }

    private void lector(String numero, String nome, String apelidos) {
        lectores.gardar(new Lector(0, numero, nome, apelidos, "Alumnado", "1º ESO", "A", null, null, null,
                false, null, 0));
    }

    @Test
    void buscaSenAcentosNinMaiusculas() {
        fondo("Memorias dun neno labrego", "Neira Vilas, Xosé", "Novela; Infancia");
        fondo("Longes do paraíso", "Fernández Paz, Agustín", "Novela xuvenil");
        assertEquals(1, fondos.buscar(FondoDao.Campo.TITULO, FondoDao.Modo.PALABRAS, "PARAISO").size());
        assertEquals(1, fondos.buscar(FondoDao.Campo.AUTOR, FondoDao.Modo.COMEZA, "neira").size());
        assertEquals(1, fondos.buscar(FondoDao.Campo.AUTOR, FondoDao.Modo.PALABRAS, "xose neira").size());
        assertEquals(2, fondos.buscar(FondoDao.Campo.MATERIA, FondoDao.Modo.PALABRAS, "novela").size());
        assertEquals(0, fondos.buscar(FondoDao.Campo.TITULO, FondoDao.Modo.FRASE, "neno memorias").size());
        assertEquals(2, fondos.buscar(FondoDao.Campo.ISBN, FondoDao.Modo.COMEZA, "9788482").size());
        assertEquals(2, fondos.listar("").size());
        // os comodíns de LIKE non deben funcionar como tal
        assertEquals(0, fondos.listar("%").size());
    }

    @Test
    void fluxoEmprestimoDevolucion() {
        long id = fondo("Memorias dun neno labrego", "Neira Vilas, Xosé", null);
        fondos.engadirExemplar(id, fondos.seguinteRexistro(), "N NEI mem", null);
        fondos.engadirExemplar(id, fondos.seguinteRexistro(), "N NEI mem", null);
        assertEquals("3", fondos.seguinteRexistro());
        lector("1", "Balbino", "Pereiro");

        Emprestimo m = emprestimos.prestar("1", "1", false);
        assertTrue(m.aberto());
        assertEquals(config.diasEmprestimo(), m.dataPrevista().toEpochDay() - m.dataEmprestimo().toEpochDay());
        assertEquals(1, fondos.porId(id).orElseThrow().numDisponibles());
        assertThrows(DataException.class, () -> emprestimos.prestar("1", "1", false), "xa prestado");

        Emprestimo r = emprestimos.renovar(m.id());
        assertEquals(1, r.renovacions());
        assertThrows(DataException.class, () -> emprestimos.renovar(m.id()), "máximo renovacións");

        Emprestimo d = emprestimos.devolver("1");
        assertFalse(d.aberto());
        assertEquals(2, fondos.porId(id).orElseThrow().numDisponibles());
        assertThrows(DataException.class, () -> emprestimos.devolver("1"));
        assertEquals(1, emprestimos.historialDoLector(lectores.porNumero("1").orElseThrow().id()).size());
    }

    @Test
    void limiteDeEmprestimosPodeForzarse() {
        config.set(ConfigDao.MAX_EMPRESTIMOS, "1");
        long id = fondo("Libro", "Autor", null);
        fondos.engadirExemplar(id, "A1", null, null);
        fondos.engadirExemplar(id, "A2", null, null);
        lector("7", "Ana", "López");
        emprestimos.prestar("7", "A1", false);
        assertThrows(EmprestimoDao.LimiteException.class, () -> emprestimos.prestar("7", "A2", false));
        assertNotNull(emprestimos.prestar("7", "A2", true));
        assertEquals(2, emprestimos.activos("lopez", false).size());
    }

    @Test
    void restriccions() {
        long id = fondo("Libro", "Autor", null);
        fondos.engadirExemplar(id, "100", null, null);
        assertThrows(DataException.class, () -> fondos.engadirExemplar(id, "100", null, null));
        lector("1", "Ana", null);
        assertThrows(DataException.class, () -> lector("1", "Outra", null));
        emprestimos.prestar("1", "100", false);
        Lector l = lectores.porNumero("1").orElseThrow();
        assertThrows(DataException.class, () -> lectores.eliminar(l));
        var ex = fondos.exemplarPorRexistro("100").orElseThrow();
        assertThrows(DataException.class, () -> fondos.cambiarBaixa(ex, true));
        emprestimos.devolver("100");
        // Con historial non se pode borrar o fondo (FK), pero si dar de baixa
        assertThrows(DataException.class, () -> fondos.eliminar(id));
        fondos.cambiarBaixa(fondos.exemplarPorRexistro("100").orElseThrow(), true);
        assertEquals(0, fondos.porId(id).orElseThrow().numExemplares());
    }

    @Test
    void informesEcopia() throws Exception {
        long id = fondo("Libro", "Autor", null);
        fondos.engadirExemplar(id, "1", null, null);
        lector("1", "Ana", "López");
        emprestimos.prestar("1", "1", false);
        ReportDao rep = new ReportDao();
        for (ReportDao.Tipo t : ReportDao.Tipo.values()) {
            ReportDao.Informe i = rep.xerar(t, null, null);
            assertFalse(i.cabeceiras().isEmpty(), t.name());
        }
        assertEquals(1, rep.xerar(ReportDao.Tipo.ACTIVOS, null, null).filas().size());
        assertEquals(0, rep.xerar(ReportDao.Tipo.VENCIDOS, null, null).filas().size());
        assertEquals("López, Ana", rep.xerar(ReportDao.Tipo.ACTIVOS, null, null).filas().get(0).get(1));

        Path copia = tmp.resolve("copia.db");
        Database.backup(copia);
        emprestimos.devolver("1");
        Database.restore(copia);
        assertEquals(1, emprestimos.activos("", false).size(), "a copia tiña o empréstimo aberto");

        Path csv = tmp.resolve("x.csv");
        Csv.escribir(csv, List.of("a", "b"), List.of(List.of("1;2", "dí \"x\"")));
        List<List<String>> lido = Csv.ler(csv);
        assertEquals(List.of("a", "b"), lido.get(0));
        assertEquals(List.of("1;2", "dí \"x\""), lido.get(1));
    }

    @Test
    void signatura() {
        assertEquals("821.134.4-3 NEI MEM", Texto.signatura("821.134.4-3", "Neira Vilas, Xosé", "Memorias dun neno"));
        assertEquals("CAS SEM", Texto.signatura(null, "Castelao", "O sempre en Galiza"));
        assertEquals("ALV", Texto.signatura("", "Álvarez", null));
    }
}
