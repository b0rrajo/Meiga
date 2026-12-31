package gal.biblioteca;

import gal.biblioteca.util.Code128;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Code128Test {

    @Test
    void numerosUsanXogoC() {
        // Inicio C (105), "10", "01", control = (105 + 10·1 + 1·2) mod 103 = 14
        int[] a = Code128.anchos("1001");
        assertEquals(4 * 6 + 7, a.length, "4 símbolos de 6 barras/espazos + parada de 7");
        assertEquals(57, Code128.modulos("1001"));
    }

    @Test
    void textoUsaXogoB() {
        assertEquals(11 * 8 + 13, Code128.modulos("ABC-12"));
        assertEquals(11 * 3 + 13, Code128.modulos("1"), "un só díxito vai en xogo B");
    }

    @Test
    void cadaSimboloSuma11Modulos() {
        for (String s : new String[]{"0", "12345", "Lector 7", "~ z", "9780000000002"}) {
            int total = 0;
            for (int w : Code128.anchos(s)) {
                assertTrue(w >= 1 && w <= 4);
                total += w;
            }
            assertEquals((total - 13) % 11, 0, s);
        }
    }

    @Test
    void limparCaracteresNonAscii() {
        assertEquals("Nunez 3", Code128.limpar(" Núñez 3 "));
        assertThrows(IllegalArgumentException.class, () -> Code128.anchos("ñ"));
    }
}
