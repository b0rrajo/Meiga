package gal.biblioteca.util;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * CSV separado por punto e coma e en UTF-8 con BOM, para que Excel e LibreOffice
 * o abran correctamente cunha configuración rexional galega/española.
 */
public final class Csv {

    public static final char SEP = ';';

    private Csv() {
    }

    public static void escribir(Path destino, List<String> cabeceiras, List<List<String>> filas) throws IOException {
        try (BufferedWriter w = Files.newBufferedWriter(destino, StandardCharsets.UTF_8)) {
            w.write('﻿');
            w.write(linha(cabeceiras));
            w.write("\r\n");
            for (List<String> f : filas) {
                w.write(linha(f));
                w.write("\r\n");
            }
        }
    }

    private static String linha(List<String> campos) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < campos.size(); i++) {
            if (i > 0) {
                sb.append(SEP);
            }
            String v = campos.get(i) == null ? "" : campos.get(i);
            if (v.indexOf(SEP) >= 0 || v.indexOf('"') >= 0 || v.indexOf('\n') >= 0 || v.indexOf('\r') >= 0) {
                v = '"' + v.replace("\"", "\"\"") + '"';
            }
            sb.append(v);
        }
        return sb.toString();
    }

    /** Le un CSV (separador ; ou , detectado na primeira linha). Admite campos entre entreComas. */
    public static List<List<String>> ler(Path orixe) throws IOException {
        String contido;
        try (BufferedReader r = Files.newBufferedReader(orixe, StandardCharsets.UTF_8)) {
            StringBuilder sb = new StringBuilder();
            char[] buf = new char[8192];
            int n;
            while ((n = r.read(buf)) > 0) {
                sb.append(buf, 0, n);
            }
            contido = sb.toString();
        } catch (java.nio.charset.MalformedInputException e) {
            contido = Files.readString(orixe, StandardCharsets.ISO_8859_1);
        }
        if (!contido.isEmpty() && contido.charAt(0) == '﻿') {
            contido = contido.substring(1);
        }
        int finPrimeira = contido.indexOf('\n');
        String primeira = finPrimeira < 0 ? contido : contido.substring(0, finPrimeira);
        char sep = primeira.chars().filter(ch -> ch == ';').count() >= primeira.chars().filter(ch -> ch == ',').count()
                ? ';' : ',';

        List<List<String>> filas = new ArrayList<>();
        List<String> fila = new ArrayList<>();
        StringBuilder campo = new StringBuilder();
        boolean entreComas = false;
        for (int i = 0; i < contido.length(); i++) {
            char c = contido.charAt(i);
            if (entreComas) {
                if (c == '"') {
                    if (i + 1 < contido.length() && contido.charAt(i + 1) == '"') {
                        campo.append('"');
                        i++;
                    } else {
                        entreComas = false;
                    }
                } else {
                    campo.append(c);
                }
            } else if (c == '"') {
                entreComas = true;
            } else if (c == sep) {
                fila.add(campo.toString());
                campo.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < contido.length() && contido.charAt(i + 1) == '\n') {
                    i++;
                }
                fila.add(campo.toString());
                campo.setLength(0);
                if (!(fila.size() == 1 && fila.get(0).isEmpty())) {
                    filas.add(fila);
                }
                fila = new ArrayList<>();
            } else {
                campo.append(c);
            }
        }
        if (!campo.isEmpty() || !fila.isEmpty()) {
            fila.add(campo.toString());
            filas.add(fila);
        }
        return filas;
    }
}
