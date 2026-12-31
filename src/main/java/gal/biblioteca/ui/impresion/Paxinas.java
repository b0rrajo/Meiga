package gal.biblioteca.ui.impresion;

import gal.biblioteca.App;
import gal.biblioteca.dao.ConfigDao;
import gal.biblioteca.ui.Ui;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.OverrunStyle;
import javafx.scene.layout.Border;
import javafx.scene.layout.BorderStroke;
import javafx.scene.layout.BorderStrokeStyle;
import javafx.scene.layout.BorderWidths;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static gal.biblioteca.i18n.I18n.tr;

/** Construtores de páxinas para os informes impresos. */
public final class Paxinas {

    static final String FONTE = "System";
    private static final double CABECEIRA = 54;
    private static final double PE = 18;
    private static final Color GRIS = Color.rgb(90, 90, 90);
    private static final Color LINHA = Color.rgb(170, 170, 170);

    private Paxinas() {
    }

    // ================================================================ marco

    /** Páxina con cabeceira (biblioteca, título, data) e pé (número de páxina). */
    static VBox paxina(String titulo, String subtitulo, int n, int total, double ancho, double alto, Node contido) {
        Label biblioteca = label(new ConfigDao().nomeBiblioteca(), 8.5, false, GRIS);
        Label tit = label(titulo, 14, true, Color.BLACK);
        Label sub = label(subtitulo == null ? "" : subtitulo, 9, false, GRIS);
        Label data = label(Ui.data(LocalDate.now()), 8.5, false, GRIS);
        VBox esquerda = new VBox(1, biblioteca, tit, sub);
        Region esp = new Region();
        HBox.setHgrow(esp, Priority.ALWAYS);
        HBox cab = new HBox(esquerda, esp, data);
        cab.setMinHeight(CABECEIRA);
        cab.setPrefHeight(CABECEIRA);
        cab.setMaxHeight(CABECEIRA);
        cab.setBorder(linha(false));

        Label app = label(App.NOME, 7.5, false, GRIS);
        Label pax = label(tr("Páxina {0} de {1}", n, total), 7.5, false, GRIS);
        Region esp2 = new Region();
        HBox.setHgrow(esp2, Priority.ALWAYS);
        HBox pe = new HBox(app, esp2, pax);
        pe.setAlignment(Pos.BOTTOM_LEFT);
        pe.setMinHeight(PE);
        pe.setPrefHeight(PE);

        Region recheo = new Region();
        VBox.setVgrow(recheo, Priority.ALWAYS);
        VBox v = new VBox(6, cab, contido, recheo, pe);
        v.setPrefSize(ancho, alto);
        v.setStyle("-fx-background-color: white;");
        return v;
    }

    static Label label(String texto, double tamano, boolean negra, Color cor) {
        Label l = new Label(texto == null ? "" : texto);
        l.setFont(Font.font(FONTE, negra ? FontWeight.BOLD : FontWeight.NORMAL, tamano));
        l.setTextFill(cor);
        l.setTextOverrun(OverrunStyle.ELLIPSIS);
        l.setMinWidth(0);
        return l;
    }

    private static Border linha(boolean arriba) {
        return new Border(new BorderStroke(LINHA, BorderStrokeStyle.SOLID, null,
                arriba ? new BorderWidths(0.6, 0, 0, 0) : new BorderWidths(0, 0, 0.6, 0)));
    }

    // ================================================================ táboa

    /** Táboa paxinada coa fila de cabeceiras repetida en cada páxina. */
    public static Impresion.Paxinador taboa(String titulo, String subtitulo, List<String> cabeceiras,
                                            List<List<String>> filas) {
        return (ancho, alto) -> {
            final double altoFila = 14.5;
            final double altoCab = 17;
            int porPaxina = Math.max(1, (int) ((alto - CABECEIRA - PE - altoCab - 20) / altoFila));
            int total = Math.max(1, (filas.size() + porPaxina - 1) / porPaxina);
            double[] anchos = anchosColumnas(cabeceiras, filas, ancho);
            List<Node> paxinas = new ArrayList<>();
            for (int p = 0; p < total; p++) {
                VBox t = new VBox();
                t.getChildren().add(fila(cabeceiras, anchos, altoCab, true, false));
                int fin = Math.min(filas.size(), (p + 1) * porPaxina);
                for (int i = p * porPaxina; i < fin; i++) {
                    t.getChildren().add(fila(filas.get(i), anchos, altoFila, false, i % 2 == 1));
                }
                if (filas.isEmpty()) {
                    t.getChildren().add(label(tr("Sen datos"), 9, false, GRIS));
                }
                String sub = (subtitulo == null || subtitulo.isBlank() ? "" : subtitulo + " · ")
                        + tr("{0} filas", filas.size());
                paxinas.add(paxina(titulo, sub, p + 1, total, ancho, alto, t));
            }
            return paxinas;
        };
    }

    private static HBox fila(List<String> valores, double[] anchos, double alto, boolean cabeceira, boolean par) {
        HBox h = new HBox();
        h.setAlignment(Pos.CENTER_LEFT);
        h.setMinHeight(alto);
        h.setPrefHeight(alto);
        h.setMaxHeight(alto);
        for (int c = 0; c < anchos.length; c++) {
            String v = c < valores.size() ? valores.get(c) : "";
            Label l = label(v, cabeceira ? 8.5 : 8.5, cabeceira, Color.BLACK);
            l.setPadding(new Insets(0, 3, 0, 3));
            l.setPrefWidth(anchos[c]);
            l.setMinWidth(anchos[c]);
            l.setMaxWidth(anchos[c]);
            if (!cabeceira && v != null && v.matches("-?\\d+([.,]\\d+)?")) {
                l.setAlignment(Pos.CENTER_RIGHT);
            }
            h.getChildren().add(l);
        }
        if (cabeceira) {
            h.setStyle("-fx-background-color: #e3e3e3;");
        } else if (par) {
            h.setStyle("-fx-background-color: #f4f4f4;");
        }
        return h;
    }

    /** Ancho proporcional ao contido de cada columna (entre 3 e 45 caracteres). */
    static double[] anchosColumnas(List<String> cab, List<List<String>> filas, double total) {
        int n = cab.size();
        double[] peso = new double[n];
        for (int c = 0; c < n; c++) {
            int max = cab.get(c).length();
            for (List<String> f : filas) {
                if (c < f.size() && f.get(c) != null) {
                    max = Math.max(max, f.get(c).length());
                }
            }
            peso[c] = Math.max(3, Math.min(45, max));
        }
        double suma = 0;
        for (double p : peso) {
            suma += p;
        }
        double[] a = new double[n];
        for (int c = 0; c < n; c++) {
            a[c] = Math.floor(total * peso[c] / suma);
        }
        return a;
    }

    // =============================================================== fichas

    /** Bloque de texto dunha ficha: título, pares etiqueta/valor e liñas adicionais. */
    public record Bloque(String titulo, String subtitulo, List<String[]> campos, List<String> linhas) {
    }

    /** Fichas unha tras outra, sen partir ningunha entre dúas páxinas (se cabe nunha). */
    public static Impresion.Paxinador fichas(String titulo, List<Bloque> bloques) {
        return (ancho, alto) -> {
            double disponible = alto - CABECEIRA - PE - 20;
            List<List<Bloque>> grupos = new ArrayList<>();
            List<Bloque> actual = new ArrayList<>();
            double usado = 0;
            for (Bloque b : bloques) {
                double h = altoEstimado(b, ancho);
                if (!actual.isEmpty() && usado + h > disponible) {
                    grupos.add(actual);
                    actual = new ArrayList<>();
                    usado = 0;
                }
                actual.add(b);
                usado += h;
            }
            if (!actual.isEmpty()) {
                grupos.add(actual);
            }
            List<Node> paxinas = new ArrayList<>();
            for (int p = 0; p < grupos.size(); p++) {
                VBox v = new VBox(10);
                for (Bloque b : grupos.get(p)) {
                    v.getChildren().add(bloque(b, ancho));
                }
                paxinas.add(paxina(titulo, tr("{0} rexistros", bloques.size()), p + 1, grupos.size(),
                        ancho, alto, v));
            }
            return paxinas;
        };
    }

    private static final double TAM_FICHA = 9.5;
    private static final double ALTO_LINHA = 13.5;

    private static double altoEstimado(Bloque b, double ancho) {
        double carsPorLinha = Math.max(20, ancho / (TAM_FICHA * 0.52));
        double h = 18 + (b.subtitulo() == null || b.subtitulo().isBlank() ? 0 : ALTO_LINHA) + 14;
        for (String[] c : b.campos()) {
            int cars = c[0].length() + 2 + (c[1] == null ? 0 : c[1].length());
            h += Math.ceil(cars / carsPorLinha) * ALTO_LINHA;
        }
        h += b.linhas().size() * 12.5;
        return h;
    }

    private static Node bloque(Bloque b, double ancho) {
        VBox v = new VBox(2);
        Label t = label(b.titulo(), 11.5, true, Color.BLACK);
        t.setWrapText(true);
        t.setMaxWidth(ancho);
        v.getChildren().add(t);
        if (b.subtitulo() != null && !b.subtitulo().isBlank()) {
            Label s = label(b.subtitulo(), TAM_FICHA, false, GRIS);
            s.setWrapText(true);
            s.setMaxWidth(ancho);
            v.getChildren().add(s);
        }
        for (String[] c : b.campos()) {
            if (c[1] == null || c[1].isBlank()) {
                continue;
            }
            Text et = new Text(c[0] + ": ");
            et.setFont(Font.font(FONTE, FontWeight.BOLD, TAM_FICHA));
            Text val = new Text(c[1]);
            val.setFont(Font.font(FONTE, TAM_FICHA));
            TextFlow tf = new TextFlow(et, val);
            tf.setMaxWidth(ancho);
            tf.setPrefWidth(ancho);
            v.getChildren().add(tf);
        }
        for (String l : b.linhas()) {
            Label x = label(l, 8.5, false, Color.BLACK);
            x.setFont(Font.font("Monospaced", 8.5));
            x.setMaxWidth(ancho);
            v.getChildren().add(x);
        }
        v.setPadding(new Insets(0, 0, 8, 0));
        v.setBorder(linha(false));
        return v;
    }

    // ============================================================== grella

    /**
     * Celas de tamaño fixo (carnés, etiquetas) colocadas en grella e centradas na páxina.
     *
     * @param saltar posicións da primeira folla que se deixan en branco (follas de etiquetas xa usadas)
     */
    public static Impresion.Paxinador grella(double anchoCela, double altoCela, double espazo, int saltar,
                                             List<Supplier<Node>> celas) {
        return (ancho, alto) -> {
            int cols = Math.max(1, (int) ((ancho + espazo) / (anchoCela + espazo)));
            int filas = Math.max(1, (int) ((alto + espazo) / (altoCela + espazo)));
            int porPaxina = cols * filas;
            double x0 = Math.max(0, (ancho - (cols * anchoCela + (cols - 1) * espazo)) / 2);
            List<Node> paxinas = new ArrayList<>();
            int pos = Math.max(0, Math.min(saltar, porPaxina - 1));
            Pane p = null;
            for (Supplier<Node> s : celas) {
                if (p == null || pos >= porPaxina) {
                    p = new Pane();
                    p.setPrefSize(ancho, alto);
                    p.setStyle("-fx-background-color: white;");
                    paxinas.add(p);
                    if (paxinas.size() > 1) {
                        pos = 0;
                    }
                }
                Node n = s.get();
                n.relocate(x0 + (pos % cols) * (anchoCela + espazo), (pos / cols) * (altoCela + espazo));
                p.getChildren().add(n);
                pos++;
            }
            return paxinas;
        };
    }

    /** Puntos tipográficos a partir de milímetros. */
    public static double mm(double mm) {
        return mm * 72.0 / 25.4;
    }
}
