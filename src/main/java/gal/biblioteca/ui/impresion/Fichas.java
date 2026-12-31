package gal.biblioteca.ui.impresion;

import gal.biblioteca.dao.FondoDao;
import gal.biblioteca.model.Exemplar;
import gal.biblioteca.model.Fondo;

import java.util.ArrayList;
import java.util.List;

import static gal.biblioteca.i18n.I18n.tr;

/** Datos dunha obra preparados para a ficha impresa e para a ficha da Consulta. */
public final class Fichas {

    private Fichas() {
    }

    public static Paxinas.Bloque fondo(Fondo f, List<Exemplar> exemplares) {
        List<String[]> c = new ArrayList<>();
        c.add(new String[]{tr("Edición"), unir(f.lugar(), f.editorial(), f.ano() == null ? null : f.ano().toString())});
        c.add(new String[]{tr("ISBN"), f.isbn()});
        c.add(new String[]{tr("CDU"), f.cdu()});
        c.add(new String[]{tr("Materias"), f.materia()});
        c.add(new String[]{tr("Idioma"), f.idioma()});
        c.add(new String[]{tr("Tipo"), f.tipo() == null ? null : tr(f.tipo())});
        c.add(new String[]{tr("Notas"), f.notas()});
        List<String> l = new ArrayList<>();
        if (!exemplares.isEmpty()) {
            l.add(tr("Exemplares") + ":");
        }
        for (Exemplar e : exemplares) {
            l.add("  " + e.rexistro() + "   " + (e.signatura() == null ? "" : e.signatura())
                    + (e.localizacion() == null ? "" : "   [" + e.localizacion() + "]") + "   — " + e.estado());
        }
        return new Paxinas.Bloque(f.titulo(), f.autor(), c, l);
    }

    public static List<Paxinas.Bloque> fondos(List<Fondo> lista) {
        FondoDao dao = new FondoDao();
        List<Paxinas.Bloque> b = new ArrayList<>();
        for (Fondo f : lista) {
            b.add(fondo(f, dao.exemplares(f.id())));
        }
        return b;
    }

    /** Ficha en texto simple (para a vista da Consulta). */
    public static String texto(Paxinas.Bloque b) {
        StringBuilder sb = new StringBuilder(b.titulo()).append('\n');
        if (b.subtitulo() != null && !b.subtitulo().isBlank()) {
            sb.append(b.subtitulo()).append('\n');
        }
        sb.append('\n');
        for (String[] c : b.campos()) {
            if (c[1] != null && !c[1].isBlank()) {
                sb.append(c[0]).append(": ").append(c[1]).append('\n');
            }
        }
        if (!b.linhas().isEmpty()) {
            sb.append('\n');
            b.linhas().forEach(x -> sb.append(x).append('\n'));
        }
        return sb.toString();
    }

    static String unir(String... partes) {
        StringBuilder sb = new StringBuilder();
        for (String p : partes) {
            if (p != null && !p.isBlank()) {
                sb.append(sb.isEmpty() ? "" : ", ").append(p);
            }
        }
        return sb.toString();
    }
}
