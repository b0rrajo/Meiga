package gal.biblioteca.auth;

import static gal.biblioteca.i18n.I18n.tr;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/**
 * Hash de contrasinais con PBKDF2-HMAC-SHA256 e sal aleatorio.
 * Formato gardado: {@code pbkdf2$<iteracións>$<sal base64>$<hash base64>}.
 */
public final class Contrasinal {

    public static final int LONXITUDE_MINIMA = 6;
    private static final int ITERACIONS = 210_000;
    private static final int BYTES_SAL = 16;
    private static final int BITS_HASH = 256;
    private static final SecureRandom RANDOM = new SecureRandom();

    private Contrasinal() {
    }

    public static String hash(char[] contrasinal) {
        byte[] sal = new byte[BYTES_SAL];
        RANDOM.nextBytes(sal);
        byte[] h = pbkdf2(contrasinal, sal, ITERACIONS);
        Base64.Encoder b64 = Base64.getEncoder();
        return "pbkdf2$" + ITERACIONS + "$" + b64.encodeToString(sal) + "$" + b64.encodeToString(h);
    }

    public static boolean verificar(char[] contrasinal, String gardado) {
        if (gardado == null) {
            return false;
        }
        String[] p = gardado.split("\\$");
        if (p.length != 4 || !"pbkdf2".equals(p[0])) {
            return false;
        }
        try {
            int iter = Integer.parseInt(p[1]);
            byte[] sal = Base64.getDecoder().decode(p[2]);
            byte[] esperado = Base64.getDecoder().decode(p[3]);
            byte[] h = pbkdf2(contrasinal, sal, iter);
            return MessageDigest.isEqual(esperado, h);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** Devolve unha mensaxe de erro se o contrasinal non é aceptable, ou null. */
    public static String validar(char[] contrasinal) {
        if (contrasinal == null || contrasinal.length < LONXITUDE_MINIMA) {
            return tr("O contrasinal debe ter polo menos {0} caracteres.", LONXITUDE_MINIMA);
        }
        boolean letra = false;
        boolean numero = false;
        for (char c : contrasinal) {
            letra |= Character.isLetter(c);
            numero |= Character.isDigit(c);
        }
        if (!letra || !numero) {
            return tr("O contrasinal debe conter letras e números.");
        }
        return null;
    }

    private static byte[] pbkdf2(char[] contrasinal, byte[] sal, int iter) {
        PBEKeySpec spec = new PBEKeySpec(contrasinal, sal, iter, BITS_HASH);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("PBKDF2 non dispoñible", e);
        } finally {
            spec.clearPassword();
        }
    }

    public static void limpar(char[] c) {
        if (c != null) {
            Arrays.fill(c, '\0');
        }
    }
}
