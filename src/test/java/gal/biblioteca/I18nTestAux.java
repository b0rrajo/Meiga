package gal.biblioteca;

import gal.biblioteca.i18n.Idioma;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

/** Le as claves dun ficheiro de tradución (para as probas). */
final class I18nTestAux {

    private I18nTestAux() {
    }

    static Set<String> claves(Idioma i) throws IOException {
        Set<String> s = new HashSet<>();
        try (InputStream in = I18nTestAux.class.getResourceAsStream("/i18n/" + i.codigo + ".txt");
             BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String l;
            while ((l = r.readLine()) != null) {
                int p = l.indexOf(" ==> ");
                if (p > 0 && !l.startsWith("#")) {
                    s.add(l.substring(0, p).replace("\\n", "\n").replace("\\t", "\t").replace("\\\\", "\\"));
                }
            }
        }
        return s;
    }
}
