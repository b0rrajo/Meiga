package gal.biblioteca.io;

import static gal.biblioteca.i18n.I18n.tr;

import gal.biblioteca.auth.Sesion;
import gal.biblioteca.dao.FondoDao;
import gal.biblioteca.db.DataException;
import gal.biblioteca.db.Jdbc;
import gal.biblioteca.model.Exemplar;
import gal.biblioteca.model.Fondo;
import gal.biblioteca.util.Csv;
import gal.biblioteca.util.Texto;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Importación e exportación do catálogo (fondos + exemplares).
 * <ul>
 *   <li>CSV: unha fila por exemplar, separado por «;», en UTF-8. Ábrese en Excel/LibreOffice.</li>
 *   <li>MARCXML: MARC21 en XML, cos exemplares no campo 952 (convención de Koha).</li>
 * </ul>
 * Na importación, as obras que xa existen (mesmo ISBN, ou mesmo título e autor) non se
 * duplican: só se lles engaden os exemplares novos.
 */
public class CatalogoIO {

    /** Columnas do CSV, na orde en que se exportan. */
    public static final List<String> COLUMNAS_CSV = /*i18n*/ List.of("Rexistro", "Signatura", "Localización", "Estado",
            "Título", "Autor", "Editorial", "Lugar", "Ano", "ISBN", "CDU", "Materias", "Idioma", "Tipo", "Notas");

    /** Resumo dunha importación. */
    public record Resultado(int rexistrosLidos, int fondosNovos, int fondosExistentes, int exemplaresNovos,
                            int exemplaresOmitidos, int rexistrosXerados, List<String> erros) {

        public String resumo() {
            StringBuilder sb = new StringBuilder();
            sb.append(tr("{0} rexistros lidos.", rexistrosLidos)).append('\n')
                    .append(tr("{0} obras novas no catálogo.", fondosNovos)).append('\n')
                    .append(tr("{0} obras xa existían (non se duplicaron).", fondosExistentes)).append('\n')
                    .append(tr("{0} exemplares engadidos.", exemplaresNovos)).append('\n');
            if (rexistrosXerados > 0) {
                sb.append(tr("{0} exemplares con número de rexistro xerado automaticamente.", rexistrosXerados))
                        .append('\n');
            }
            if (exemplaresOmitidos > 0) {
                sb.append(tr("{0} exemplares omitidos porque o seu número de rexistro xa existía.", exemplaresOmitidos))
                        .append('\n');
            }
            if (!erros.isEmpty()) {
                sb.append('\n').append(tr("{0} erros:", erros.size()));
                erros.stream().limit(15).forEach(e -> sb.append("\n  ").append(e));
                if (erros.size() > 15) {
                    sb.append("\n  …");
                }
            }
            return sb.toString();
        }
    }

    /** Exemplar lido dun ficheiro (rexistro baleiro = xerar). */
    public record ExemplarIn(String rexistro, String signatura, String localizacion, boolean baixa) {
    }

    /** Obra lida dun ficheiro, cos seus exemplares. */
    public record FondoIn(Fondo fondo, List<ExemplarIn> exemplares, String orixe) {
    }

    private final FondoDao fondos = new FondoDao();

    // ================================================================ EXPORTAR

    /** Devolve o número de filas escritas. */
    public int exportarCsv(Path destino) throws IOException {
        List<List<String>> filas = new ArrayList<>();
        for (Fondo f : fondos.listar("")) {
            List<Exemplar> exs = fondos.exemplares(f.id());
            if (exs.isEmpty()) {
                filas.add(filaCsv(null, f));
            }
            for (Exemplar e : exs) {
                filas.add(filaCsv(e, f));
            }
        }
        Csv.escribir(destino, COLUMNAS_CSV.stream().map(c -> tr(c)).toList(), filas);
        return filas.size();
    }

    private static List<String> filaCsv(Exemplar e, Fondo f) {
        return Arrays.asList(
                e == null ? "" : e.rexistro(), e == null ? "" : e.signatura(), e == null ? "" : e.localizacion(),
                e == null ? "" : e.estado(), f.titulo(), f.autor(), f.editorial(), f.lugar(),
                f.ano() == null ? "" : f.ano().toString(), f.isbn(), f.cdu(), f.materia(), f.idioma(),
                f.tipo() == null ? "" : tr(f.tipo()),
                f.notas());
    }

    /** Devolve o número de rexistros bibliográficos escritos. */
    public int exportarMarcXml(Path destino) throws IOException {
        List<FondoIn> lista = new ArrayList<>();
        for (Fondo f : fondos.listar("")) {
            List<ExemplarIn> exs = fondos.exemplares(f.id()).stream()
                    .map(e -> new ExemplarIn(e.rexistro(), e.signatura(), e.localizacion(), e.baixa()))
                    .toList();
            lista.add(new FondoIn(f, exs, null));
        }
        MarcXml.escribir(destino, lista);
        return lista.size();
    }

    // ================================================================ IMPORTAR

    public Resultado importarCsv(Path orixe) throws IOException {
        Sesion.requirirXestion();
        List<List<String>> filas = Csv.ler(orixe);
        if (filas.isEmpty()) {
            throw new DataException(tr("O ficheiro está baleiro."));
        }
        Map<String, Integer> col = new java.util.HashMap<>();
        List<String> cab = filas.get(0);
        for (int i = 0; i < cab.size(); i++) {
            String canonica = campoDaCabeceira(cab.get(i));
            if (canonica != null) {
                col.putIfAbsent(canonica, i);
            }
        }
        if (!col.containsKey("titulo")) {
            throw new DataException(tr("O CSV debe ter unha columna «Título». Columnas atopadas: {0}", cab));
        }
        List<FondoIn> lidos = new ArrayList<>();
        List<String> erros = new ArrayList<>();
        for (int i = 1; i < filas.size(); i++) {
            List<String> r = filas.get(i);
            String titulo = val(r, col, "titulo");
            if (titulo.isEmpty()) {
                if (r.stream().anyMatch(v -> !v.isBlank())) {
                    erros.add(tr("Liña {0}: sen título", i + 1));
                }
                continue;
            }
            Integer ano = ano(val(r, col, "ano"));
            String tipo = gal.biblioteca.i18n.I18n.canonico(val(r, col, "tipo"), Fondo.TIPOS);
            Fondo f = new Fondo(0, titulo, val(r, col, "autor"), val(r, col, "editorial"), val(r, col, "lugar"),
                    ano, val(r, col, "isbn"), val(r, col, "cdu"), val(r, col, "materia"), val(r, col, "idioma"),
                    tipo.isEmpty() ? "Libro" : tipo, val(r, col, "notas"), null, 0, 0);
            List<ExemplarIn> exs = new ArrayList<>();
            String rex = val(r, col, "rexistro");
            String estado = Texto.normalizar(val(r, col, "estado"));
            // Unha fila sen rexistro nin signatura nin estado é unha obra sen exemplares
            // (así a exporta Meiga), salvo que o CSV non teña columna de rexistro.
            String c = val(r, col, "copias");
            boolean ten = !rex.isEmpty() || !val(r, col, "signatura").isEmpty() || !estado.isEmpty()
                    || !col.containsKey("rexistro") || !c.isEmpty();
            int copias = 1;
            if (!c.isEmpty()) {
                try {
                    copias = Math.max(0, Math.min(500, Integer.parseInt(c)));
                } catch (NumberFormatException e) {
                    erros.add(tr("Liña {0}: número de exemplares non válido («{1}»)", i + 1, c));
                }
            }
            if (ten) {
                for (int k = 0; k < copias; k++) {
                    exs.add(new ExemplarIn(k == 0 ? rex : "", val(r, col, "signatura"),
                            val(r, col, "localizacion"), ESTADOS_BAIXA.contains(estado)));
                }
            }
            lidos.add(new FondoIn(f, exs, tr("Liña {0}", i + 1)));
        }
        return gardar(lidos, erros);
    }

    public Resultado importarMarcXml(Path orixe) throws IOException {
        Sesion.requirirXestion();
        List<String> erros = new ArrayList<>();
        List<FondoIn> lidos = MarcXml.ler(orixe, erros);
        return gardar(lidos, erros);
    }

    /** Garda todo nunha única transacción: ou se importa todo ou nada. */
    Resultado gardar(List<FondoIn> lidos, List<String> erros) {
        int[] n = new int[5]; // novos, existentes, exNovos, exOmitidos, xerados
        Jdbc.tx(c -> {
            long seguinte = seguinteRexistro(c);
            for (FondoIn in : lidos) {
                Fondo f = in.fondo();
                Long id = buscarExistente(c, f);
                if (id == null) {
                    id = Jdbc.update(c, """
                                    INSERT INTO fondos(titulo, autor, editorial, lugar, ano, isbn, cdu, materia,
                                      idioma, tipo, notas) VALUES(?,?,?,?,?,?,?,?,?,?,?)""",
                            f.titulo().trim(), Texto.ouNull(f.autor()), Texto.ouNull(f.editorial()),
                            Texto.ouNull(f.lugar()), f.ano(), Texto.ouNull(f.isbn()), Texto.ouNull(f.cdu()),
                            Texto.ouNull(f.materia()), Texto.ouNull(f.idioma()),
                            Texto.baleiro(f.tipo()) ? "Libro" : f.tipo().trim(), Texto.ouNull(f.notas()));
                    n[0]++;
                } else {
                    n[1]++;
                }
                for (ExemplarIn e : in.exemplares()) {
                    String rex = Texto.ouNull(e.rexistro());
                    if (rex == null) {
                        do {
                            rex = String.valueOf(seguinte++);
                        } while (existeRexistro(c, rex));
                        n[4]++;
                    } else if (existeRexistro(c, rex)) {
                        n[3]++;
                        continue;
                    }
                    String sig = Texto.baleiro(e.signatura())
                            ? Texto.signatura(f.cdu(), f.autor(), f.titulo()) : e.signatura().trim();
                    Jdbc.update(c, "INSERT INTO exemplares(fondo_id, rexistro, signatura, localizacion, baixa) "
                                    + "VALUES(?,?,?,?,?)",
                            id, rex, Texto.ouNull(sig), Texto.ouNull(e.localizacion()), e.baixa());
                    n[2]++;
                }
            }
            return null;
        });
        return new Resultado(lidos.size(), n[0], n[1], n[2], n[3], n[4], erros);
    }

    /** Mesma obra: mesmo ISBN (sen guións); se non hai ISBN, mesmo título e autor. */
    private static Long buscarExistente(Connection c, Fondo f) throws SQLException {
        String isbn = isbnNormal(f.isbn());
        if (!isbn.isEmpty()) {
            return Jdbc.one(c, "SELECT id FROM fondos WHERE upper(replace(replace(isbn,'-',''),' ','')) = ? LIMIT 1",
                    rs -> rs.getLong(1), isbn).orElse(null);
        }
        return Jdbc.one(c, """
                        SELECT id FROM fondos WHERE norm(titulo) = ? AND norm(coalesce(autor,'')) = ?
                          AND (isbn IS NULL OR isbn = '') LIMIT 1""",
                rs -> rs.getLong(1), Texto.normalizar(f.titulo()), Texto.normalizar(f.autor())).orElse(null);
    }

    private static boolean existeRexistro(Connection c, String rex) throws SQLException {
        return Jdbc.one(c, "SELECT 1 FROM exemplares WHERE rexistro = ?", rs -> 1, rex).isPresent();
    }

    private static long seguinteRexistro(Connection c) throws SQLException {
        return Jdbc.one(c, """
                        SELECT coalesce(max(CAST(rexistro AS INTEGER)), 0) + 1 FROM exemplares
                        WHERE rexistro <> '' AND rexistro NOT GLOB '*[^0-9]*'""",
                rs -> rs.getLong(1)).orElse(1L);
    }

    static String isbnNormal(String isbn) {
        return isbn == null ? "" : isbn.replaceAll("[^0-9Xx]", "").toUpperCase(java.util.Locale.ROOT);
    }

    /** Primeiro número de 4 cifras (admite «2001», «c2001», «[2001?]»...). */
    static Integer ano(String s) {
        if (s == null) {
            return null;
        }
        var m = java.util.regex.Pattern.compile("(\\d{4})").matcher(s);
        return m.find() ? Integer.valueOf(m.group(1)) : null;
    }

    private static String val(List<String> r, Map<String, Integer> col, String campo) {
        Integer i = col.get(campo);
        return i != null && i < r.size() && r.get(i) != null ? r.get(i).trim() : "";
    }

    private static final java.util.Set<String> ESTADOS_BAIXA = gal.biblioteca.i18n.I18n.variantes("De baixa");

    /** Campo interno para unha cabeceira de CSV en calquera idioma, ou null. */
    private static String campoDaCabeceira(String cabeceira) {
        String n = Texto.normalizar(cabeceira);
        String c = SINONIMOS.get(n);
        if (c != null) {
            return c;
        }
        String[] internos = {"rexistro", "signatura", "localizacion", "estado", "titulo", "autor", "editorial",
                "lugar", "ano", "isbn", "cdu", "materia", "idioma", "tipo", "notas"};
        for (int i = 0; i < COLUMNAS_CSV.size(); i++) {
            if (gal.biblioteca.i18n.I18n.variantes(COLUMNAS_CSV.get(i)).contains(n)) {
                return internos[i];
            }
        }
        if (gal.biblioteca.i18n.I18n.variantes("Exemplares").contains(n)) {
            return "copias";
        }
        return null;
    }

    /** Nomes de columna recoñecidos (normalizados) → campo interno. */
    private static final Map<String, String> SINONIMOS = Map.ofEntries(
            Map.entry("rexistro", "rexistro"), Map.entry("registro", "rexistro"),
            Map.entry("n rexistro", "rexistro"), Map.entry("nº rexistro", "rexistro"),
            Map.entry("numero de rexistro", "rexistro"), Map.entry("codigo de barras", "rexistro"),
            Map.entry("barcode", "rexistro"),
            Map.entry("signatura", "signatura"), Map.entry("callnumber", "signatura"),
            Map.entry("localizacion", "localizacion"), Map.entry("ubicacion", "localizacion"),
            Map.entry("estado", "estado"),
            Map.entry("titulo", "titulo"), Map.entry("title", "titulo"),
            Map.entry("autor", "autor"), Map.entry("autora", "autor"), Map.entry("author", "autor"),
            Map.entry("editorial", "editorial"), Map.entry("publisher", "editorial"),
            Map.entry("lugar", "lugar"), Map.entry("lugar de edicion", "lugar"),
            Map.entry("ano", "ano"), Map.entry("año", "ano"), Map.entry("ano de publicacion", "ano"),
            Map.entry("year", "ano"),
            Map.entry("isbn", "isbn"), Map.entry("cdu", "cdu"),
            Map.entry("materias", "materia"), Map.entry("materia", "materia"), Map.entry("subject", "materia"),
            Map.entry("idioma", "idioma"), Map.entry("language", "idioma"),
            Map.entry("tipo", "tipo"), Map.entry("tipo de documento", "tipo"),
            Map.entry("notas", "notas"), Map.entry("nota", "notas"),
            Map.entry("exemplares", "copias"), Map.entry("copias", "copias"), Map.entry("ejemplares", "copias"));
}
