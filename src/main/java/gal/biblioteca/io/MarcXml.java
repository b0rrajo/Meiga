package gal.biblioteca.io;

import static gal.biblioteca.i18n.I18n.tr;

import gal.biblioteca.db.DataException;
import gal.biblioteca.model.Fondo;
import gal.biblioteca.util.Texto;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lectura e escritura de MARC21 en XML (MARCXML, http://www.loc.gov/MARC21/slim).
 *
 * <pre>
 *  020 $a ISBN              080 $a CDU               100 $a Autor
 *  245 $a Título            260 $a Lugar $b Editorial $c Ano (tamén se le 264)
 *  500 $a Notas             546 $a Idioma            650 $a Materia (unha por campo)
 *  952 exemplar (Koha): $p rexistro · $o signatura · $c localización · $0 baixa (1)
 * </pre>
 */
final class MarcXml {

    static final String NS = "http://www.loc.gov/MARC21/slim";

    private MarcXml() {
    }

    // ------------------------------------------------------------- escribir

    static void escribir(Path destino, List<CatalogoIO.FondoIn> lista) throws IOException {
        try (OutputStream out = Files.newOutputStream(destino)) {
            XMLStreamWriter w = XMLOutputFactory.newInstance().createXMLStreamWriter(out, "UTF-8");
            w.writeStartDocument("UTF-8", "1.0");
            w.writeCharacters("\n");
            w.writeStartElement("marc", "collection", NS);
            w.writeNamespace("marc", NS);
            for (CatalogoIO.FondoIn in : lista) {
                rexistro(w, in);
            }
            w.writeCharacters("\n");
            w.writeEndElement();
            w.writeEndDocument();
            w.close();
        } catch (XMLStreamException e) {
            throw new IOException("Erro escribindo o MARCXML: " + e.getMessage(), e);
        }
    }

    private static void rexistro(XMLStreamWriter w, CatalogoIO.FondoIn in) throws XMLStreamException {
        Fondo f = in.fondo();
        w.writeCharacters("\n  ");
        w.writeStartElement("marc", "record", NS);
        el(w, "leader", null, "     n" + tipoLeader(f.tipo()) + " a22     7a 4500");
        if (!Texto.baleiro(f.isbn())) {
            campo(w, "020", ' ', ' ', 'a', f.isbn());
        }
        if (!Texto.baleiro(f.cdu())) {
            campo(w, "080", ' ', ' ', 'a', f.cdu());
        }
        if (!Texto.baleiro(f.autor())) {
            campo(w, "100", '1', ' ', 'a', f.autor());
        }
        campo(w, "245", Texto.baleiro(f.autor()) ? '0' : '1', '0', 'a', f.titulo());
        if (!Texto.baleiro(f.lugar()) || !Texto.baleiro(f.editorial()) || f.ano() != null) {
            Map<Character, String> sf = new LinkedHashMap<>();
            sf.put('a', f.lugar());
            sf.put('b', f.editorial());
            sf.put('c', f.ano() == null ? null : f.ano().toString());
            campo(w, "260", ' ', ' ', sf);
        }
        if (!Texto.baleiro(f.notas())) {
            campo(w, "500", ' ', ' ', 'a', f.notas());
        }
        if (!Texto.baleiro(f.idioma())) {
            campo(w, "546", ' ', ' ', 'a', f.idioma());
        }
        if (!Texto.baleiro(f.materia())) {
            for (String m : f.materia().split("[;,]")) {
                if (!m.isBlank()) {
                    campo(w, "650", ' ', '4', 'a', m.trim());
                }
            }
        }
        for (CatalogoIO.ExemplarIn e : in.exemplares()) {
            Map<Character, String> sf = new LinkedHashMap<>();
            sf.put('p', e.rexistro());
            sf.put('o', e.signatura());
            sf.put('c', e.localizacion());
            sf.put('0', e.baixa() ? "1" : null);
            campo(w, "952", ' ', ' ', sf);
        }
        w.writeCharacters("\n  ");
        w.writeEndElement();
    }

    private static void campo(XMLStreamWriter w, String tag, char i1, char i2, char code, String valor)
            throws XMLStreamException {
        Map<Character, String> sf = new LinkedHashMap<>();
        sf.put(code, valor);
        campo(w, tag, i1, i2, sf);
    }

    private static void campo(XMLStreamWriter w, String tag, char i1, char i2, Map<Character, String> sf)
            throws XMLStreamException {
        w.writeCharacters("\n    ");
        w.writeStartElement("marc", "datafield", NS);
        w.writeAttribute("tag", tag);
        w.writeAttribute("ind1", String.valueOf(i1));
        w.writeAttribute("ind2", String.valueOf(i2));
        for (var e : sf.entrySet()) {
            if (!Texto.baleiro(e.getValue())) {
                w.writeCharacters("\n      ");
                el(w, "subfield", String.valueOf(e.getKey()), e.getValue().trim());
            }
        }
        w.writeCharacters("\n    ");
        w.writeEndElement();
    }

    private static void el(XMLStreamWriter w, String nome, String code, String texto) throws XMLStreamException {
        if (!"subfield".equals(nome)) {
            w.writeCharacters("\n    ");
        }
        w.writeStartElement("marc", nome, NS);
        if (code != null) {
            w.writeAttribute("code", code);
        }
        w.writeCharacters(texto);
        w.writeEndElement();
    }

    /** Posicións 06-07 da cabeceira MARC segundo o tipo de documento. */
    static String tipoLeader(String tipo) {
        return switch (tipo == null ? "" : tipo) {
            case "Revista" -> "as";
            case "Audiovisual" -> "gm";
            case "Material sonoro" -> "jm";
            case "Recurso electrónico" -> "mm";
            case "Mapa" -> "em";
            case "Outro" -> "rm";
            default -> "am";
        };
    }

    static String tipoDesdeLeader(String leader) {
        if (leader == null || leader.length() < 8) {
            return "Libro";
        }
        char t = leader.charAt(6);
        char nivel = leader.charAt(7);
        return switch (t) {
            case 'a', 't' -> nivel == 's' ? "Revista" : "Libro";
            case 'g', 'k' -> "Audiovisual";
            case 'i', 'j' -> "Material sonoro";
            case 'm' -> "Recurso electrónico";
            case 'e', 'f' -> "Mapa";
            default -> "Outro";
        };
    }

    // ----------------------------------------------------------------- ler

    static List<CatalogoIO.FondoIn> ler(Path orixe, List<String> erros) throws IOException {
        Document doc;
        try {
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            dbf.setNamespaceAware(true);
            // Seguridade: sen DTD nin entidades externas (XXE)
            dbf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            dbf.setXIncludeAware(false);
            dbf.setExpandEntityReferences(false);
            DocumentBuilder db = dbf.newDocumentBuilder();
            db.setErrorHandler(null);
            doc = db.parse(orixe.toFile());
        } catch (ParserConfigurationException | SAXException e) {
            throw new DataException(tr("O ficheiro non é un MARCXML válido: {0}", e.getMessage()), e);
        }
        NodeList recs = doc.getElementsByTagNameNS("*", "record");
        if (recs.getLength() == 0) {
            throw new DataException(tr("Non se atopou ningún rexistro <record> no ficheiro."));
        }
        List<CatalogoIO.FondoIn> out = new ArrayList<>();
        for (int i = 0; i < recs.getLength(); i++) {
            Element r = (Element) recs.item(i);
            String orixeTxt = "Rexistro " + (i + 1);
            Element le = primeiro(r, "leader");
            // Sen trim: as posicións da cabeceira MARC son fixas e empeza con espazos
            String leader = le == null || le.getTextContent() == null ? "" : le.getTextContent();
            String titulo = unir(sub(r, "245", 'a'), sub(r, "245", 'b'));
            titulo = limparPuntuacion(titulo);
            if (titulo.isEmpty()) {
                erros.add(orixeTxt + ": sen título (245 $a)");
                continue;
            }
            String autor = limparPuntuacion(primeiroNonBaleiro(sub(r, "100", 'a'), sub(r, "110", 'a'),
                    sub(r, "700", 'a')));
            String lugar = limparPuntuacion(primeiroNonBaleiro(sub(r, "260", 'a'), sub(r, "264", 'a')));
            String editorial = limparPuntuacion(primeiroNonBaleiro(sub(r, "260", 'b'), sub(r, "264", 'b')));
            Integer ano = CatalogoIO.ano(primeiroNonBaleiro(sub(r, "260", 'c'), sub(r, "264", 'c'),
                    controlfield008Ano(r)));
            String isbn = sub(r, "020", 'a');
            if (!isbn.isEmpty()) {
                isbn = isbn.split("\\s")[0]; // «978... (rúst.)» → só o número
            }
            List<String> materias = new ArrayList<>();
            for (String tag : new String[]{"650", "651", "600", "610", "655"}) {
                for (Element df : campos(r, tag)) {
                    String m = limparPuntuacion(subDe(df, 'a'));
                    if (!m.isEmpty() && !materias.contains(m)) {
                        materias.add(m);
                    }
                }
            }
            List<String> notas = new ArrayList<>();
            for (Element df : campos(r, "500")) {
                String n = subDe(df, 'a');
                if (!n.isEmpty()) {
                    notas.add(n);
                }
            }
            String idioma = primeiroNonBaleiro(sub(r, "546", 'a'), sub(r, "041", 'a'));
            Fondo f = new Fondo(0, titulo, autor, editorial, lugar, ano, isbn,
                    limparPuntuacion(sub(r, "080", 'a')), String.join(", ", materias), idioma,
                    tipoDesdeLeader(leader), String.join(" ", notas), null, 0, 0);

            List<CatalogoIO.ExemplarIn> exs = new ArrayList<>();
            for (Element df : campos(r, "952")) {
                String baixa0 = subDe(df, '0');
                exs.add(new CatalogoIO.ExemplarIn(subDe(df, 'p'), subDe(df, 'o'), subDe(df, 'c'),
                        !baixa0.isEmpty() && !"0".equals(baixa0)));
            }
            out.add(new CatalogoIO.FondoIn(f, exs, orixeTxt));
        }
        return out;
    }

    private static String controlfield008Ano(Element r) {
        NodeList cf = r.getElementsByTagNameNS("*", "controlfield");
        for (int i = 0; i < cf.getLength(); i++) {
            Element e = (Element) cf.item(i);
            if ("008".equals(e.getAttribute("tag"))) {
                String t = texto(e);
                return t.length() >= 11 ? t.substring(7, 11) : "";
            }
        }
        return "";
    }

    private static List<Element> campos(Element r, String tag) {
        List<Element> out = new ArrayList<>();
        NodeList dfs = r.getElementsByTagNameNS("*", "datafield");
        for (int i = 0; i < dfs.getLength(); i++) {
            Element df = (Element) dfs.item(i);
            if (tag.equals(df.getAttribute("tag"))) {
                out.add(df);
            }
        }
        return out;
    }

    private static String sub(Element r, String tag, char code) {
        for (Element df : campos(r, tag)) {
            String v = subDe(df, code);
            if (!v.isEmpty()) {
                return v;
            }
        }
        return "";
    }

    private static String subDe(Element df, char code) {
        NodeList sfs = df.getElementsByTagNameNS("*", "subfield");
        for (int i = 0; i < sfs.getLength(); i++) {
            Element sf = (Element) sfs.item(i);
            if (String.valueOf(code).equals(sf.getAttribute("code"))) {
                return texto(sf);
            }
        }
        return "";
    }

    private static Element primeiro(Element r, String nome) {
        NodeList l = r.getElementsByTagNameNS("*", nome);
        return l.getLength() == 0 ? null : (Element) l.item(0);
    }

    private static String texto(Element e) {
        return e == null || e.getTextContent() == null ? "" : e.getTextContent().trim();
    }

    private static String primeiroNonBaleiro(String... v) {
        for (String s : v) {
            if (s != null && !s.isBlank()) {
                return s.trim();
            }
        }
        return "";
    }

    private static String unir(String a, String b) {
        a = limparPuntuacion(a);
        b = limparPuntuacion(b);
        return b.isEmpty() ? a : a + ": " + b;
    }

    /** Quita a puntuación ISBD final («Título /», «Vigo :», «Galaxia,»). */
    static String limparPuntuacion(String s) {
        if (s == null) {
            return "";
        }
        return s.trim().replaceAll("[\\s/:;,=]+$", "").replaceAll("^\\[(.*)]$", "$1").trim();
    }
}
