package gal.biblioteca;

import gal.biblioteca.i18n.I18n;
import gal.biblioteca.i18n.Idioma;
import gal.biblioteca.model.Fondo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comproba que os textos do código teñen tradución. Se engade un tr("...") novo,
 * engada a súa tradución a src/main/resources/i18n/es.txt (e, mellor, aos demais idiomas).
 */
class I18nTest {

    private static final Pattern TR = Pattern.compile("\\btr\\(\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final Pattern MARCA = Pattern.compile("/\\*i18n\\*/");
    private static final Pattern LITERAL = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"");

    @AfterEach
    void restaurar() {
        I18n.establecer(Idioma.POR_DEFECTO);
    }

    static Set<String> clavesDoCodigo() throws IOException {
        Set<String> k = new LinkedHashSet<>();
        try (Stream<Path> s = Files.walk(Path.of("src/main/java"))) {
            for (Path p : s.filter(f -> f.toString().endsWith(".java")).toList()) {
                String src = Files.readString(p);
                Matcher m = TR.matcher(src);
                while (m.find()) {
                    k.add(desescaparJava(m.group(1)));
                }
                Matcher mk = MARCA.matcher(src);
                while (mk.find()) {
                    String resto = src.substring(mk.end());
                    Matcher l = LITERAL.matcher(resto);
                    if (resto.stripLeading().startsWith("\"")) {
                        if (l.find()) {
                            k.add(desescaparJava(l.group(1)));
                        }
                        continue;
                    }
                    int fin = resto.indexOf(';');
                    l = LITERAL.matcher(resto.substring(0, fin));
                    while (l.find()) {
                        k.add(desescaparJava(l.group(1)));
                    }
                }
            }
        }
        return k;
    }

    private static String desescaparJava(String s) {
        return s.replace("\\\"", "\"").replace("\\n", "\n").replace("\\t", "\t").replace("\\\\", "\\");
    }

    @Test
    void espanolCompletoEVariablesCorrectas() throws IOException {
        Set<String> claves = clavesDoCodigo();
        assertTrue(claves.size() > 300, "deberían atoparse os textos do código");
        for (Idioma i : Idioma.values()) {
            if (i == Idioma.GL) {
                continue;
            }
            List<String> faltan = new ArrayList<>();
            Set<String> enFicheiro = I18nTestAux.claves(i);
            for (String k : claves) {
                String t = I18n.tr(i, k);
                Set<String> vk = new TreeSet<>(variables(k));
                Set<String> vt = new TreeSet<>(variables(t));
                assertEquals(vk, vt, i + ": as variables {n} non coinciden en «" + k + "»");
                if (!enFicheiro.contains(k) && i != Idioma.ES) {
                    faltan.add(k);
                }
            }
            if (!faltan.isEmpty()) {
                System.out.println("Aviso: " + faltan.size() + " textos sen tradución en " + i + ": " + faltan);
            }
        }
        List<String> faltanEs = new ArrayList<>();
        Set<String> enEs = I18nTestAux.claves(Idioma.ES);
        for (String k : claves) {
            if (!enEs.contains(k)) {
                faltanEs.add(k);
            }
        }
        assertTrue(faltanEs.isEmpty(), "Textos sen tradución ao español (idioma por defecto): " + faltanEs);
    }

    private static List<String> variables(String s) {
        List<String> v = new ArrayList<>();
        Matcher m = Pattern.compile("\\{\\d+}").matcher(s);
        while (m.find()) {
            v.add(m.group());
        }
        return v;
    }

    @Test
    void formatoEApostrofos() {
        I18n.establecer(Idioma.CA);
        assertEquals("Voleu eliminar l'exemplar 7?", I18n.tr("Eliminar o exemplar {0}?", 7));
        I18n.establecer(Idioma.GL);
        assertEquals("Páxina 2 de 5", I18n.tr("Páxina {0} de {1}", 2, 5));
        assertEquals("texto sen tradución {0}", I18n.tr("texto sen tradución {0}", new Object[0]));
    }

    @Test
    void reconhecerValoresDoutrosIdiomas() {
        assertEquals("Libro", I18n.canonico("Llibre", Fondo.TIPOS));
        assertEquals("Libro", I18n.canonico("liburua", Fondo.TIPOS));
        assertEquals("Revista", I18n.canonico("REVISTA", Fondo.TIPOS));
        assertEquals("Cómic", I18n.canonico("Cómic", Fondo.TIPOS));
        assertTrue(I18n.variantes("De baixa").contains("de baja"));
        assertEquals(Idioma.CA, Idioma.desde("ca_ES"));
        assertEquals(Idioma.CA, Idioma.desde("valencià"));
        assertNull(Idioma.desde("fr"));
    }
}
