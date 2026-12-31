package gal.biblioteca.util;

import java.util.ArrayList;
import java.util.List;

/**
 * Codificador de códigos de barras Code 128 (ISO/IEC 15417), sen dependencias.
 * Usa o xogo C (pares de díxitos) para números, que dá códigos máis curtos,
 * e o xogo B para o resto de texto ASCII.
 */
public final class Code128 {

    /** Anchos barra/espazo de cada símbolo (0–105) e do símbolo de parada (106). */
    private static final String[] PATRONS = {
            "212222", "222122", "222221", "121223", "121322", "131222", "122213", "122312", "132212", "221213",
            "221312", "231212", "112232", "122132", "122231", "113222", "123122", "123221", "223211", "221132",
            "221231", "213212", "223112", "312131", "311222", "321122", "321221", "312212", "322112", "322211",
            "212123", "212321", "232121", "111323", "131123", "131321", "112313", "132113", "132311", "211313",
            "231113", "231311", "112133", "112331", "132131", "113123", "113321", "133121", "313121", "211331",
            "231131", "213113", "213311", "213131", "311123", "311321", "331121", "312113", "312311", "332111",
            "314111", "221411", "431111", "111224", "111422", "121124", "121421", "141122", "141221", "112214",
            "112412", "122114", "122411", "142112", "142211", "241211", "221114", "413111", "241112", "134111",
            "111242", "121142", "121241", "114212", "124112", "124211", "411212", "421112", "421211", "212141",
            "214121", "412121", "111143", "111341", "131141", "114113", "114311", "411113", "411311", "113141",
            "114131", "311141", "411131", "211412", "211214", "211232", "2331112"};

    private static final int START_B = 104;
    private static final int START_C = 105;
    private static final int CODE_B = 100;
    private static final int STOP = 106;

    private Code128() {
    }

    /** Valores dos símbolos (inicio + datos + control), sen o de parada. */
    static List<Integer> simbolos(String texto) {
        if (texto == null || texto.isEmpty()) {
            throw new IllegalArgumentException("Texto baleiro");
        }
        for (char c : texto.toCharArray()) {
            if (c < 32 || c > 126) {
                throw new IllegalArgumentException("Carácter non permitido no código de barras: «" + c + "»");
            }
        }
        List<Integer> v = new ArrayList<>();
        boolean dixitos = texto.chars().allMatch(Character::isDigit);
        if (dixitos && texto.length() >= 2) {
            int pares = texto.length() / 2 * 2;
            v.add(START_C);
            for (int i = 0; i < pares; i += 2) {
                v.add(Integer.parseInt(texto.substring(i, i + 2)));
            }
            if (pares < texto.length()) {
                v.add(CODE_B);
                v.add(texto.charAt(pares) - 32);
            }
        } else {
            v.add(START_B);
            for (char c : texto.toCharArray()) {
                v.add(c - 32);
            }
        }
        int suma = v.get(0);
        for (int i = 1; i < v.size(); i++) {
            suma += v.get(i) * i;
        }
        v.add(suma % 103);
        return v;
    }

    /**
     * Anchos en módulos, alternando barra e espazo e empezando por barra.
     * Non inclúe as zonas silenciosas (deixar 10 módulos en branco a cada lado).
     */
    public static int[] anchos(String texto) {
        List<Integer> s = simbolos(texto);
        s.add(STOP);
        StringBuilder p = new StringBuilder();
        for (int v : s) {
            p.append(PATRONS[v]);
        }
        int[] a = new int[p.length()];
        for (int i = 0; i < a.length; i++) {
            a[i] = p.charAt(i) - '0';
        }
        return a;
    }

    /** Ancho total en módulos (sen zonas silenciosas). */
    public static int modulos(String texto) {
        int t = 0;
        for (int w : anchos(texto)) {
            t += w;
        }
        return t;
    }

    /** Texto apto para código de barras: substitúe os caracteres fóra de ASCII. */
    public static String limpar(String texto) {
        if (texto == null) {
            return "";
        }
        String n = java.text.Normalizer.normalize(texto.trim(), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        StringBuilder sb = new StringBuilder();
        for (char c : n.toCharArray()) {
            sb.append(c >= 32 && c <= 126 ? c : '?');
        }
        return sb.toString();
    }
}
