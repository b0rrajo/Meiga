package gal.biblioteca.util;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Utilidades de texto: normalización para buscas e xeración de signaturas. */
public final class Texto {

    private Texto() {
    }

    /** Minúsculas, sen diacríticos e con espazos colapsados. */
    public static String normalizar(String s) {
        if (s == null) {
            return "";
        }
        String n = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        return n.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }

    public static boolean baleiro(String s) {
        return s == null || s.isBlank();
    }

    public static String ouNull(String s) {
        return baleiro(s) ? null : s.trim();
    }

    public static List<String> palabras(String s) {
        String n = normalizar(s);
        return n.isEmpty() ? List.of() : Arrays.asList(n.split(" "));
    }

    /** Escapa os comodíns de LIKE (úsase con ESCAPE '\'). */
    public static String escaparLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /**
     * Signatura topográfica clásica (tixuelo): CDU / 3 letras do autor / 3 letras do título.
     * Exemplo: "821.134.4-3 CAS SEM".
     */
    public static String signatura(String cdu, String autor, String titulo) {
        StringBuilder sb = new StringBuilder();
        if (!baleiro(cdu)) {
            sb.append(cdu.trim());
        }
        String a = tresLetras(autor);
        if (!a.isEmpty()) {
            sb.append(sb.isEmpty() ? "" : " ").append(a);
        }
        String t = tresLetras(saltarArtigo(titulo));
        if (!t.isEmpty()) {
            sb.append(sb.isEmpty() ? "" : " ").append(t);
        }
        return sb.toString();
    }

    private static String tresLetras(String s) {
        if (baleiro(s)) {
            return "";
        }
        String n = Normalizer.normalize(s.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}+", "")
                .replaceAll("[^\\p{L}]", "");
        n = n.toUpperCase(Locale.ROOT);
        return n.length() <= 3 ? n : n.substring(0, 3);
    }

    private static final List<String> ARTIGOS = List.of(
            "o ", "a ", "os ", "as ", "un ", "unha ", "el ", "la ", "los ", "las ", "lo ", "the ", "an ", "le ", "les ");

    private static String saltarArtigo(String titulo) {
        if (baleiro(titulo)) {
            return titulo;
        }
        String t = titulo.trim();
        String low = t.toLowerCase(Locale.ROOT);
        for (String art : ARTIGOS) {
            if (low.startsWith(art) && t.length() > art.length()) {
                return t.substring(art.length());
            }
        }
        return t;
    }
}
