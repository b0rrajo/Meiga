package gal.biblioteca.i18n;

import gal.biblioteca.util.Texto;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.Writer;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;

/**
 * Traducións da interface.
 *
 * <p>Os textos do código están en galego e son a clave: {@code tr("Gardar")}.
 * Para cada idioma hai un ficheiro {@code /i18n/<código>.txt} con liñas
 * {@code texto en galego ==> tradución}. Os valores variables van como
 * {0}, {1}...: {@code tr("Eliminar o exemplar {0}?", rexistro)}.
 * Se falta unha tradución úsase a española e, se tampouco existe, o galego.
 *
 * <p>Orde para escoller o idioma ao arrancar:
 * <ol>
 *   <li>propiedade {@code -Dmeiga.idioma=gl}</li>
 *   <li>o escollido polo usuario no programa ({@code ~/Meiga/preferencias.properties})</li>
 *   <li>o escollido no instalador ({@code instalacion.properties} xunto ao programa)</li>
 *   <li>se non hai ningún, o programa pregunta no primeiro arranque (por defecto, español)</li>
 * </ol>
 */
public final class I18n {

    public static final String SEPARADOR = " ==> ";
    private static final String FICHEIRO_PREFERENCIAS = "preferencias.properties";
    private static final String FICHEIRO_INSTALACION = "instalacion.properties";

    private static final Map<Idioma, Map<String, String>> CACHE = new EnumMap<>(Idioma.class);
    private static volatile Idioma actual = Idioma.POR_DEFECTO;

    private I18n() {
    }

    // ------------------------------------------------------------ traducir

    /** Traduce un texto (en galego) ao idioma actual e substitúe {0}, {1}... polos argumentos. */
    public static String tr(String gl, Object... args) {
        String t = traducir(actual, gl);
        return args.length == 0 ? t : formatar(t, args);
    }

    /** Tradución a un idioma concreto (sen cambiar o actual). */
    public static String tr(Idioma idioma, String gl, Object... args) {
        String t = traducir(idioma, gl);
        return args.length == 0 ? t : formatar(t, args);
    }

    private static String traducir(Idioma idioma, String gl) {
        if (gl == null) {
            return "";
        }
        if (idioma == Idioma.GL) {
            return gl;
        }
        String t = taboa(idioma).get(gl);
        if (t == null && idioma != Idioma.ES) {
            t = taboa(Idioma.ES).get(gl);
        }
        return t == null ? gl : t;
    }

    /** Substitución simple de {n}: non usa MessageFormat para non romper os apóstrofos (l', d'...). */
    static String formatar(String modelo, Object... args) {
        StringBuilder sb = new StringBuilder(modelo.length() + 16);
        for (int i = 0; i < modelo.length(); i++) {
            char c = modelo.charAt(i);
            if (c == '{') {
                int fin = modelo.indexOf('}', i);
                if (fin > i + 1) {
                    String n = modelo.substring(i + 1, fin);
                    if (n.chars().allMatch(Character::isDigit)) {
                        int idx = Integer.parseInt(n);
                        sb.append(idx < args.length ? String.valueOf(args[idx]) : "{" + n + "}");
                        i = fin;
                        continue;
                    }
                }
            }
            sb.append(c);
        }
        return sb.toString();
    }

    /**
     * O texto en galego e todas as súas traducións, normalizados (sen acentos, en minúsculas).
     * Serve para recoñecer valores importados doutro idioma (cabeceiras de CSV, estados...).
     */
    public static Set<String> variantes(String gl) {
        Set<String> s = new LinkedHashSet<>();
        s.add(Texto.normalizar(gl));
        for (Idioma i : Idioma.values()) {
            s.add(Texto.normalizar(tr(i, gl)));
        }
        return s;
    }

    /** Devolve o valor canónico (galego) da lista cuxa tradución nalgún idioma coincide co texto. */
    public static String canonico(String texto, String... valores) {
        if (texto == null) {
            return null;
        }
        String n = Texto.normalizar(texto);
        for (String v : valores) {
            if (variantes(v).contains(n)) {
                return v;
            }
        }
        return texto.trim();
    }

    // ------------------------------------------------------- idioma actual

    public static Idioma actual() {
        return actual;
    }

    public static void establecer(Idioma idioma) {
        actual = idioma == null ? Idioma.POR_DEFECTO : idioma;
        Locale.setDefault(actual.locale());
    }

    private static synchronized Map<String, String> taboa(Idioma idioma) {
        return CACHE.computeIfAbsent(idioma, I18n::cargar);
    }

    private static Map<String, String> cargar(Idioma idioma) {
        Map<String, String> m = new HashMap<>();
        try (InputStream in = I18n.class.getResourceAsStream("/i18n/" + idioma.codigo + ".txt")) {
            if (in == null) {
                return Collections.emptyMap();
            }
            ler(new InputStreamReader(in, StandardCharsets.UTF_8), m);
        } catch (IOException e) {
            System.err.println("Non se puideron cargar as traducións " + idioma.codigo + ": " + e.getMessage());
        }
        return m;
    }

    /** Formato: unha entrada por liña, «orixe ==> tradución». \n e \t van escapados. # = comentario. */
    static void ler(Reader r, Map<String, String> destino) throws IOException {
        BufferedReader br = new BufferedReader(r);
        String linha;
        while ((linha = br.readLine()) != null) {
            if (linha.isBlank() || linha.startsWith("#")) {
                continue;
            }
            int sep = linha.indexOf(SEPARADOR);
            if (sep <= 0) {
                continue;
            }
            String clave = desescapar(linha.substring(0, sep));
            String valor = desescapar(linha.substring(sep + SEPARADOR.length()));
            if (!valor.isEmpty()) {
                destino.put(clave, valor);
            }
        }
    }

    static String desescapar(String s) {
        if (s.indexOf('\\') < 0) {
            return s;
        }
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(++i);
                sb.append(switch (n) {
                    case 'n' -> '\n';
                    case 't' -> '\t';
                    default -> n;
                });
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    // ------------------------------------------------- preferencias gardadas

    /** Cartafol de datos do usuario (o mesmo da base de datos por defecto). */
    public static Path cartafolDatos() {
        return Path.of(System.getProperty("user.home"), "Meiga");
    }

    /** Idioma inicial ou vacío se aínda non se escolleu ningún (primeiro arranque). */
    public static Optional<Idioma> idiomaInicial() {
        Idioma i = Idioma.desde(System.getProperty("meiga.idioma"));
        if (i == null) {
            i = idiomaGardado().orElse(null);
        }
        if (i == null) {
            i = idiomaInstalacion().orElse(null);
        }
        return Optional.ofNullable(i);
    }

    public static Optional<Idioma> idiomaGardado() {
        return Optional.ofNullable(Idioma.desde(lerPropiedade(cartafolDatos().resolve(FICHEIRO_PREFERENCIAS),
                "idioma")));
    }

    /** Idioma que escribiu o instalador de Windows no cartafol do programa. */
    public static Optional<Idioma> idiomaInstalacion() {
        for (Path dir : cartafoisPrograma()) {
            Idioma i = Idioma.desde(lerPropiedade(dir.resolve(FICHEIRO_INSTALACION), "idioma"));
            if (i != null) {
                return Optional.of(i);
            }
        }
        return Optional.empty();
    }

    /** Garda o idioma escollido polo usuario para os próximos arranques. */
    public static void gardar(Idioma idioma) {
        Path f = cartafolDatos().resolve(FICHEIRO_PREFERENCIAS);
        Properties p = new Properties();
        try {
            if (Files.exists(f)) {
                try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                    p.load(r);
                }
            }
            p.setProperty("idioma", idioma.codigo);
            Files.createDirectories(f.getParent());
            try (Writer w = Files.newBufferedWriter(f, StandardCharsets.UTF_8)) {
                p.store(w, "Preferencias de MEIGA");
            }
        } catch (IOException e) {
            System.err.println("Non se puido gardar o idioma: " + e.getMessage());
        }
    }

    private static String lerPropiedade(Path f, String clave) {
        if (!Files.isRegularFile(f)) {
            return null;
        }
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
            p.load(r);
            return p.getProperty(clave);
        } catch (IOException | IllegalArgumentException e) {
            return null;
        }
    }

    /** Cartafol do .jar (app/ en jpackage) e o seu pai (raíz da instalación). */
    private static java.util.List<Path> cartafoisPrograma() {
        java.util.List<Path> l = new java.util.ArrayList<>();
        try {
            Path jar = Path.of(I18n.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path dir = Files.isDirectory(jar) ? jar : jar.getParent();
            if (dir != null) {
                l.add(dir);
                if (dir.getParent() != null) {
                    l.add(dir.getParent());
                }
            }
        } catch (URISyntaxException | RuntimeException ignored) {
            // sen cartafol do programa
        }
        String app = System.getProperty("jpackage.app-path");
        if (app != null) {
            Path p = Path.of(app).getParent();
            if (p != null) {
                l.add(p);
                l.add(p.resolve("app"));
            }
        }
        return l;
    }
}
