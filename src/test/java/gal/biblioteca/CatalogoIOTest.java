package gal.biblioteca;

import gal.biblioteca.dao.FondoDao;
import gal.biblioteca.db.Database;
import gal.biblioteca.io.CatalogoIO;
import gal.biblioteca.model.Fondo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class CatalogoIOTest {

    @TempDir
    Path tmp;
    FondoDao fondos;
    CatalogoIO io;

    @BeforeEach
    void setUp() {
        Database.init(tmp.resolve("c.db"));
        fondos = new FondoDao();
        io = new CatalogoIO();
    }

    @Test
    void importarCsvSenDuplicar() throws Exception {
        Path csv = tmp.resolve("c.csv");
        Files.writeString(csv, """
                Título;Autor;ISBN;Ano;Rexistro;Estado;Exemplares
                Memorias dun neno labrego;Neira Vilas, Xosé;978-84-8288-000-1;c2001;10;;
                Memorias dun neno labrego;Neira Vilas, Xosé;9788482880001;2001;11;De baixa;
                Longes do paraíso;Fernández Paz, Agustín;;2006;;;3
                ;;;;;;
                """);
        CatalogoIO.Resultado r = io.importarCsv(csv);
        assertEquals(2, r.fondosNovos(), r.resumo());
        assertEquals(1, r.fondosExistentes(), "o mesmo ISBN con ou sen guións é a mesma obra");
        assertEquals(5, r.exemplaresNovos());
        assertEquals(3, r.rexistrosXerados());
        assertTrue(fondos.exemplarPorRexistro("11").orElseThrow().baixa());
        assertEquals(2001, fondos.listar("neno").get(0).ano());

        // Volver importar o mesmo ficheiro: os rexistros 10 e 11 omítense
        CatalogoIO.Resultado r2 = io.importarCsv(csv);
        assertEquals(0, r2.fondosNovos());
        assertEquals(2, r2.exemplaresOmitidos());
    }

    @Test
    void idaEVoltaCsvEMarcXml() throws Exception {
        long id = fondos.gardar(new Fondo(0, "O sempre en Galiza", "Castelao", "Akal", "Madrid", 1977,
                "84-7339-000-0", "32", "Política, Galicia", "Galego", "Libro", null, null, 0, 0));
        fondos.engadirExemplar(id, "1", "32 CAS sem", "Sala");
        fondos.engadirExemplar(id, "2", "32 CAS sem", null);
        fondos.gardar(new Fondo(0, "Revista sen exemplares", null, null, null, null, null, null, null, null,
                "Revista", null, null, 0, 0));

        for (String ext : new String[]{"csv", "xml"}) {
            Path f = tmp.resolve("cat." + ext);
            if (ext.equals("csv")) {
                assertEquals(3, io.exportarCsv(f));
            } else {
                assertEquals(2, io.exportarMarcXml(f));
            }
            Database.init(tmp.resolve("novo-" + ext + ".db"));
            CatalogoIO.Resultado r = ext.equals("csv") ? io.importarCsv(f) : io.importarMarcXml(f);
            assertEquals(2, r.fondosNovos(), ext + "\n" + r.resumo());
            assertEquals(2, r.exemplaresNovos(), ext);
            assertEquals(0, r.rexistrosXerados(), ext);
            Fondo c = fondos.listar("castelao").get(0);
            assertEquals("Akal", c.editorial(), ext);
            assertEquals(1977, c.ano(), ext);
            assertEquals("32 CAS sem", fondos.exemplarPorRexistro("1").orElseThrow().signatura(), ext);
            assertEquals("Sala", fondos.exemplarPorRexistro("1").orElseThrow().localizacion(), ext);
            assertEquals("Revista", fondos.listar("revista").get(0).tipo(), ext);
            assertEquals(0, fondos.listar("revista").get(0).numExemplares(), ext);
            Database.init(tmp.resolve("c.db"));
        }
    }
}
