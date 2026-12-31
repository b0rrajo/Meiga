package gal.biblioteca.dao;

import static gal.biblioteca.i18n.I18n.tr;

import gal.biblioteca.db.Jdbc;

import java.sql.ResultSetMetaData;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Listaxes e estatísticas. Cada informe devolve cabeceiras + filas de texto. */
public class ReportDao {

    public record Informe(String titulo, List<String> cabeceiras, List<List<String>> filas) {
    }

    public enum Tipo {
        /*i18n*/
        ACTIVOS("Empréstimos en curso"),
        VENCIDOS("Empréstimos fóra de prazo"),
        MAIS_PRESTADOS("Obras máis prestadas"),
        LECTORES_ACTIVOS("Lectores con máis empréstimos"),
        POR_CURSO("Empréstimos por curso"),
        POR_CDU("Fondos por materia (CDU)"),
        RESUMO("Resumo xeral");

        private final String etiqueta;

        Tipo(String etiqueta) {
            this.etiqueta = etiqueta;
        }

        @Override
        public String toString() {
            return etiqueta();
        }

        /** Nome traducido ao idioma actual. */
        public String etiqueta() {
            return tr(etiqueta);
        }
    }

    /**
     * @param desde data inicial para os informes de actividade (pode ser null)
     * @param ata   data final (pode ser null)
     */
    /** Informes dispoñibles: sen módulo escolar non ten sentido «Empréstimos por curso». */
    public static java.util.List<Tipo> tipos(boolean escolar) {
        return java.util.Arrays.stream(Tipo.values()).filter(t -> escolar || t != Tipo.POR_CURSO).toList();
    }

    /** Como {@link #xerar(Tipo, LocalDate, LocalDate)}, quitando a columna «Curso» se non é escolar. */
    public Informe xerar(Tipo tipo, LocalDate desde, LocalDate ata, boolean escolar) {
        Informe i = xerar(tipo, desde, ata);
        int col = i.cabeceiras().indexOf("Curso");
        if (escolar || col < 0 || tipo == Tipo.POR_CURSO) {
            return i;
        }
        List<String> cab = new ArrayList<>(i.cabeceiras());
        cab.remove(col);
        List<List<String>> filas = new ArrayList<>();
        for (List<String> f : i.filas()) {
            List<String> n = new ArrayList<>(f);
            if (col < n.size()) {
                n.remove(col);
            }
            filas.add(n);
        }
        return new Informe(i.titulo(), cab, filas);
    }

    /** Textos que proveñen das consultas SQL (cabeceiras e valores fixos), para traducilos. */
    static final List<String> TEXTOS_SQL = /*i18n*/ List.of("Nº lector", "Lector", "Curso", "Rexistro", "Título",
            "Prestado", "Devolver antes de", "Data prevista", "Días de atraso", "Autor", "Empréstimos",
            "Lectores distintos", "(sen curso)", "Clase CDU", "(sen CDU)", "Materia", "Títulos", "Exemplares",
            "Obras xerais", "Filosofía. Psicoloxía", "Relixión", "Ciencias sociais", "Ciencias puras",
            "Ciencias aplicadas", "Arte. Deportes", "Lingua. Literatura", "Xeografía. Historia", "Indicador", "Valor",
            "Títulos no catálogo", "Exemplares activos", "Exemplares de baixa", "Lectores activos",
            "Empréstimos en curso", "Empréstimos fóra de prazo", "Empréstimos no período",
            "Lectores distintos no período");

    /**
     * Informe listo para amosar: sen a columna «Curso» se non é escolar e con cabeceiras e
     * valores fixos traducidos ao idioma actual.
     */
    public Informe xerarTraducido(Tipo tipo, LocalDate desde, LocalDate ata, boolean escolar) {
        Informe i = xerar(tipo, desde, ata, escolar);
        List<String> cab = i.cabeceiras().stream().map(c -> tr(c)).toList();
        java.util.Set<String> fixos = new java.util.HashSet<>(TEXTOS_SQL);
        List<List<String>> filas = new ArrayList<>();
        for (List<String> f : i.filas()) {
            filas.add(f.stream().map(v -> fixos.contains(v) ? tr(v) : v).toList());
        }
        return new Informe(tipo.etiqueta(), cab, filas);
    }

    public Informe xerar(Tipo tipo, LocalDate desde, LocalDate ata) {
        String d = desde == null ? "0000-01-01" : desde.toString();
        String a = ata == null ? "9999-12-31" : ata.toString();
        String hoxe = LocalDate.now().toString();
        return switch (tipo) {
            case ACTIVOS -> consulta(tipo, """
                    SELECT l.numero AS "Nº lector",
                      trim(coalesce(l.apelidos,'') || ', ' || l.nome, ', ') AS "Lector",
                      trim(coalesce(l.curso,'') || ' ' || coalesce(l.grupo,'')) AS "Curso",
                      e.rexistro AS "Rexistro", f.titulo AS "Título",
                      m.data_emprestimo AS "Prestado", m.data_prevista AS "Devolver antes de"
                    FROM emprestimos m JOIN exemplares e ON e.id = m.exemplar_id
                      JOIN fondos f ON f.id = e.fondo_id JOIN lectores l ON l.id = m.lector_id
                    WHERE m.data_devolucion IS NULL
                    ORDER BY l.curso, l.grupo, norm(l.apelidos)""");
            case VENCIDOS -> consulta(tipo, """
                    SELECT l.numero AS "Nº lector",
                      trim(coalesce(l.apelidos,'') || ', ' || l.nome, ', ') AS "Lector",
                      trim(coalesce(l.curso,'') || ' ' || coalesce(l.grupo,'')) AS "Curso",
                      e.rexistro AS "Rexistro", f.titulo AS "Título",
                      m.data_prevista AS "Data prevista",
                      CAST(julianday(?) - julianday(m.data_prevista) AS INTEGER) AS "Días de atraso"
                    FROM emprestimos m JOIN exemplares e ON e.id = m.exemplar_id
                      JOIN fondos f ON f.id = e.fondo_id JOIN lectores l ON l.id = m.lector_id
                    WHERE m.data_devolucion IS NULL AND m.data_prevista < ?
                    ORDER BY l.curso, l.grupo, norm(l.apelidos)""", hoxe, hoxe);
            case MAIS_PRESTADOS -> consulta(tipo, """
                    SELECT f.titulo AS "Título", coalesce(f.autor,'') AS "Autor", count(*) AS "Empréstimos"
                    FROM emprestimos m JOIN exemplares e ON e.id = m.exemplar_id JOIN fondos f ON f.id = e.fondo_id
                    WHERE m.data_emprestimo BETWEEN ? AND ?
                    GROUP BY f.id ORDER BY count(*) DESC, norm(f.titulo) LIMIT 100""", d, a);
            case LECTORES_ACTIVOS -> consulta(tipo, """
                    SELECT l.numero AS "Nº lector",
                      trim(coalesce(l.apelidos,'') || ', ' || l.nome, ', ') AS "Lector",
                      trim(coalesce(l.curso,'') || ' ' || coalesce(l.grupo,'')) AS "Curso",
                      count(*) AS "Empréstimos"
                    FROM emprestimos m JOIN lectores l ON l.id = m.lector_id
                    WHERE m.data_emprestimo BETWEEN ? AND ?
                    GROUP BY l.id ORDER BY count(*) DESC, norm(l.apelidos) LIMIT 100""", d, a);
            case POR_CURSO -> consulta(tipo, """
                    SELECT coalesce(l.curso, '(sen curso)') AS "Curso", count(*) AS "Empréstimos",
                      count(DISTINCT l.id) AS "Lectores distintos"
                    FROM emprestimos m JOIN lectores l ON l.id = m.lector_id
                    WHERE m.data_emprestimo BETWEEN ? AND ?
                    GROUP BY l.curso ORDER BY l.curso""", d, a);
            case POR_CDU -> consulta(tipo, """
                    SELECT CASE WHEN f.cdu IS NULL OR f.cdu = '' THEN '(sen CDU)' ELSE substr(trim(f.cdu), 1, 1) END AS "Clase CDU",
                      CASE substr(trim(coalesce(f.cdu,'')), 1, 1)
                        WHEN '0' THEN 'Obras xerais' WHEN '1' THEN 'Filosofía. Psicoloxía'
                        WHEN '2' THEN 'Relixión' WHEN '3' THEN 'Ciencias sociais'
                        WHEN '5' THEN 'Ciencias puras' WHEN '6' THEN 'Ciencias aplicadas'
                        WHEN '7' THEN 'Arte. Deportes' WHEN '8' THEN 'Lingua. Literatura'
                        WHEN '9' THEN 'Xeografía. Historia' ELSE '' END AS "Materia",
                      count(DISTINCT f.id) AS "Títulos", count(e.id) AS "Exemplares"
                    FROM fondos f LEFT JOIN exemplares e ON e.fondo_id = f.id AND e.baixa = 0
                    GROUP BY 1 ORDER BY 1""");
            case RESUMO -> consulta(tipo, """
                    SELECT 'Títulos no catálogo' AS "Indicador", (SELECT count(*) FROM fondos) AS "Valor"
                    UNION ALL SELECT 'Exemplares activos', (SELECT count(*) FROM exemplares WHERE baixa = 0)
                    UNION ALL SELECT 'Exemplares de baixa', (SELECT count(*) FROM exemplares WHERE baixa = 1)
                    UNION ALL SELECT 'Lectores activos', (SELECT count(*) FROM lectores WHERE baixa = 0)
                    UNION ALL SELECT 'Empréstimos en curso', (SELECT count(*) FROM emprestimos WHERE data_devolucion IS NULL)
                    UNION ALL SELECT 'Empréstimos fóra de prazo',
                      (SELECT count(*) FROM emprestimos WHERE data_devolucion IS NULL AND data_prevista < ?)
                    UNION ALL SELECT 'Empréstimos no período',
                      (SELECT count(*) FROM emprestimos WHERE data_emprestimo BETWEEN ? AND ?)
                    UNION ALL SELECT 'Lectores distintos no período',
                      (SELECT count(DISTINCT lector_id) FROM emprestimos WHERE data_emprestimo BETWEEN ? AND ?)""",
                    hoxe, d, a, d, a);
        };
    }

    private Informe consulta(Tipo tipo, String sql, Object... params) {
        List<String> cab = new ArrayList<>();
        List<List<String>> filas = Jdbc.query(sql, rs -> {
            ResultSetMetaData md = rs.getMetaData();
            if (cab.isEmpty()) {
                for (int i = 1; i <= md.getColumnCount(); i++) {
                    cab.add(md.getColumnLabel(i));
                }
            }
            List<String> fila = new ArrayList<>();
            for (int i = 1; i <= md.getColumnCount(); i++) {
                String v = rs.getString(i);
                fila.add(v == null ? "" : v);
            }
            return fila;
        }, params);
        if (cab.isEmpty()) {
            cab.addAll(cabeceirasBaleiras(sql));
        }
        return new Informe(tipo.etiqueta(), cab, filas);
    }

    /** Extrae os alias "entre comiñas" para mostrar as cabeceiras aínda que non haxa filas. */
    private static List<String> cabeceirasBaleiras(String sql) {
        List<String> out = new ArrayList<>();
        var m = java.util.regex.Pattern.compile("AS \"([^\"]+)\"").matcher(sql);
        while (m.find()) {
            if (!out.contains(m.group(1))) {
                out.add(m.group(1));
            }
        }
        return out;
    }
}
