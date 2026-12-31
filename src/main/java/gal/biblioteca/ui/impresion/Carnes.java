package gal.biblioteca.ui.impresion;

import gal.biblioteca.dao.ConfigDao;
import gal.biblioteca.model.Exemplar;
import gal.biblioteca.model.Lector;
import gal.biblioteca.ui.Formulario;
import gal.biblioteca.ui.Ui;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static gal.biblioteca.i18n.I18n.tr;

/** Carnés de lector e etiquetas de exemplar, ambos con código de barras. */
public final class Carnes {

    /** Tamaño tarxeta de crédito (ISO/IEC 7810 ID-1): 85,6 × 54 mm. */
    public static final double CARNE_ANCHO = Paxinas.mm(85.6);
    public static final double CARNE_ALTO = Paxinas.mm(54);
    /** Etiqueta adhesiva habitual de 3 × 7 por folla A4: 63,5 × 38,1 mm. */
    public static final double ETIQUETA_ANCHO = Paxinas.mm(63.5);
    public static final double ETIQUETA_ALTO = Paxinas.mm(38.1);

    private static final Color COR = Color.web("#23474b");

    private Carnes() {
    }

    // ================================================================ carnés

    /** Pide as opcións e amosa a vista previa dos carnés. */
    public static void imprimirCarnes(List<Lector> lectores) {
        if (lectores.isEmpty()) {
            Ui.aviso(tr("Seleccione polo menos un lector."));
            return;
        }
        ConfigDao config = new ConfigDao();
        boolean escolar = config.moduloEscolar();
        LocalDate hoxe = LocalDate.now();
        int ano = hoxe.getMonthValue() >= 9 ? hoxe.getYear() : hoxe.getYear() - 1;
        String validezPorDefecto = escolar
                ? tr("Curso {0}/{1}", String.valueOf(ano), String.format("%02d", (ano + 1) % 100))
                : tr("Válido ata o 31/12/{0}", String.valueOf(hoxe.getYear()));

        Dialog<Object[]> d = new Dialog<>();
        d.setTitle(tr("Carnés de lector"));
        d.setHeaderText(tr("{0} carnés", lectores.size()));
        d.initOwner(Ui.owner());
        Formulario f = new Formulario();
        TextField validez = f.engadir(tr("Texto de validez"), new TextField(validezPorDefecto));
        Spinner<Integer> posicion = f.engadir(tr("Comezar na posición"), new Spinner<>(1, 10, 1));
        Label axuda = new Label(tr("Tamaño tarxeta de crédito (85,6 × 54 mm), 10 por folla A4. Imprima a escala real (100 %) e recorte polas liñas."));
        axuda.setWrapText(true);
        axuda.getStyleClass().add("axuda");
        f.engadir("", axuda);
        ButtonType ok = new ButtonType(tr("Vista previa…"), ButtonBar.ButtonData.OK_DONE);
        d.getDialogPane().getButtonTypes().addAll(ok, Ui.cancelar());
        d.getDialogPane().setContent(f);
        d.setResultConverter(bt -> bt == ok ? new Object[]{validez.getText(), posicion.getValue()} : null);
        d.showAndWait().ifPresent(r -> {
            String nomeBiblioteca = config.nomeBiblioteca();
            Image logo = logo();
            List<Supplier<Node>> celas = new ArrayList<>();
            for (Lector l : lectores) {
                celas.add(() -> carne(l, nomeBiblioteca, (String) r[0], escolar, logo));
            }
            Impresion.vistaPrevia(tr("Carnés de lector"),
                    Paxinas.grella(CARNE_ANCHO, CARNE_ALTO, Paxinas.mm(2), (Integer) r[1] - 1, celas));
        });
    }

    /** Debuxo dun carné. */
    public static Node carne(Lector l, String biblioteca, String validez, boolean escolar, Image logo) {
        // Banda superior: logo e biblioteca
        ImageView iv = new ImageView(logo);
        iv.setFitWidth(26);
        iv.setFitHeight(26);
        iv.setPreserveRatio(true);
        Label bib = Paxinas.label(biblioteca, 8.5, true, Color.WHITE);
        bib.setWrapText(true);
        bib.setMaxHeight(22);
        Label tipoCarne = Paxinas.label(tr("CARNÉ DE LECTOR"), 6.5, false, Color.web("#e2b25c"));
        VBox txt = new VBox(0, bib, tipoCarne);
        HBox banda = new HBox(6, iv, txt);
        banda.setAlignment(Pos.CENTER_LEFT);
        banda.setPadding(new Insets(4, 8, 4, 8));
        banda.setBackground(new javafx.scene.layout.Background(new javafx.scene.layout.BackgroundFill(
                COR, new javafx.scene.layout.CornerRadii(6, 6, 0, 0, false), Insets.EMPTY)));
        banda.setMinHeight(34);
        banda.setMaxHeight(34);

        Label nome = Paxinas.label(l.nomeCompleto(), 11.5, true, Color.BLACK);
        nome.setMaxWidth(CARNE_ANCHO - 16);
        String detalle = tr("Nº {0}", l.numero()) + "   ·   " + tr(l.tipo() == null ? "" : l.tipo());
        Label det = Paxinas.label(detalle, 8, false, Color.rgb(60, 60, 60));
        VBox datos = new VBox(1, nome, det);
        if (escolar && !l.cursoGrupo().isBlank()) {
            datos.getChildren().add(Paxinas.label(tr("Curso: {0}", l.cursoGrupo()), 8, false, Color.rgb(60, 60, 60)));
        }
        if (validez != null && !validez.isBlank()) {
            datos.getChildren().add(Paxinas.label(validez, 7, false, Color.rgb(110, 110, 110)));
        }
        datos.setPadding(new Insets(4, 8, 0, 8));

        Node barras = CodigoBarras.nodo(l.numero(), CARNE_ANCHO - 24, 26, true);
        StackPane zonaBarras = new StackPane(barras);
        zonaBarras.setPadding(new Insets(0, 0, 4, 0));

        Region recheo = new Region();
        VBox.setVgrow(recheo, javafx.scene.layout.Priority.ALWAYS);
        VBox v = new VBox(banda, datos, recheo, zonaBarras);
        return marco(v, CARNE_ANCHO, CARNE_ALTO, 6);
    }

    // ============================================================ etiquetas

    /** Pide a posición inicial e amosa a vista previa das etiquetas dos exemplares. */
    public static void imprimirEtiquetas(List<Exemplar> exemplares) {
        if (exemplares.isEmpty()) {
            Ui.aviso(tr("Non hai exemplares para imprimir."));
            return;
        }
        Dialog<Integer> d = new Dialog<>();
        d.setTitle(tr("Etiquetas de exemplares"));
        d.setHeaderText(tr("{0} etiquetas", exemplares.size()));
        d.initOwner(Ui.owner());
        Formulario f = new Formulario();
        Spinner<Integer> posicion = f.engadir(tr("Comezar na posición"), new Spinner<>(1, 40, 1));
        Label axuda = new Label(tr("Etiquetas de 63,5 × 38,1 mm (3 × 7 por folla A4). Para aproveitar unha folla xa empezada, indique a primeira etiqueta libre (contando de esquerda a dereita)."));
        axuda.setWrapText(true);
        axuda.setMaxWidth(360);
        axuda.getStyleClass().add("axuda");
        f.engadir("", axuda);
        ButtonType ok = new ButtonType(tr("Vista previa…"), ButtonBar.ButtonData.OK_DONE);
        d.getDialogPane().getButtonTypes().addAll(ok, Ui.cancelar());
        d.getDialogPane().setContent(f);
        d.setResultConverter(bt -> bt == ok ? posicion.getValue() : null);
        d.showAndWait().ifPresent(pos -> {
            String biblioteca = new ConfigDao().nomeBiblioteca();
            List<Supplier<Node>> celas = new ArrayList<>();
            for (Exemplar e : exemplares) {
                celas.add(() -> etiqueta(e, biblioteca));
            }
            Impresion.vistaPrevia(tr("Etiquetas de exemplares"),
                    Paxinas.grella(ETIQUETA_ANCHO, ETIQUETA_ALTO, 0, pos - 1, celas));
        });
    }

    /** Etiqueta de lombo/tixuelo: signatura, título e código de barras do rexistro. */
    public static Node etiqueta(Exemplar e, String biblioteca) {
        double w = ETIQUETA_ANCHO - 14;
        Label bib = Paxinas.label(biblioteca, 6.5, false, Color.rgb(90, 90, 90));
        bib.setMaxWidth(w);
        Label sig = Paxinas.label(e.signatura() == null ? "" : e.signatura(), 11, true, Color.BLACK);
        sig.setMaxWidth(w);
        Label tit = Paxinas.label(e.titulo(), 7.5, false, Color.BLACK);
        tit.setMaxWidth(w);
        Node barras = CodigoBarras.nodo(e.rexistro(), w, 30, true);
        Region recheo = new Region();
        VBox.setVgrow(recheo, javafx.scene.layout.Priority.ALWAYS);
        VBox v = new VBox(1, bib, sig, tit, recheo, barras);
        v.setAlignment(Pos.TOP_CENTER);
        v.setPadding(new Insets(5, 7, 4, 7));
        return marco(v, ETIQUETA_ANCHO, ETIQUETA_ALTO, 4);
    }

    // ============================================================== común

    /** Contedor de tamaño fixo cun bordo fino (guía de corte). */
    private static Region marco(Region contido, double ancho, double alto, double radio) {
        StackPane s = new StackPane(contido);
        s.setPrefSize(ancho, alto);
        s.setMinSize(ancho, alto);
        s.setMaxSize(ancho, alto);
        s.setStyle("-fx-background-color: white; -fx-border-color: #b0b0b0; -fx-border-width: 0.5; "
                + "-fx-border-radius: " + radio + "; -fx-background-radius: " + radio + ";");
        return s;
    }

    static Image logo() {
        try (InputStream in = Carnes.class.getResourceAsStream("/icon.png")) {
            return in == null ? null : new Image(in);
        } catch (IOException e) {
            return null;
        }
    }
}
