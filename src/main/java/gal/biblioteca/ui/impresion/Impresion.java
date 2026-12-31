package gal.biblioteca.ui.impresion;

import gal.biblioteca.ui.Ui;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.print.PageLayout;
import javafx.print.PageOrientation;
import javafx.print.Paper;
import javafx.print.Printer;
import javafx.print.PrinterJob;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.transform.Scale;

import java.util.List;

import static gal.biblioteca.i18n.I18n.tr;

/**
 * Vista previa e impresión. Cada informe é un {@link Paxinador} que constrúe as páxinas
 * para un tamaño de área imprimible; así a mesma función serve para a vista previa
 * (coa impresora por defecto) e para a impresión real (coa que escolla o usuario).
 */
public final class Impresion {

    /** Constrúe as páxinas para unha área imprimible de ancho × alto puntos (1 pt = 1/72"). */
    @FunctionalInterface
    public interface Paxinador {
        List<Node> paxinas(double ancho, double alto);
    }

    /** A4 con marxes de 1,5 cm, por se non hai ningunha impresora instalada. */
    private static final double A4_ANCHO = 595 - 2 * 42.5;
    private static final double A4_ALTO = 842 - 2 * 42.5;

    private Impresion() {
    }

    /** Amosa a vista previa cos botóns Imprimir e Pechar. */
    public static void vistaPrevia(String titulo, Paxinador paxinador) {
        vistaPrevia(titulo, paxinador, PageOrientation.PORTRAIT);
    }

    public static void vistaPrevia(String titulo, Paxinador paxinador, PageOrientation orientacionInicial) {
        Dialog<Void> d = new Dialog<>();
        d.setTitle(tr("Vista previa: {0}", titulo));
        d.initOwner(Ui.owner());
        d.setResizable(true);
        d.getDialogPane().getButtonTypes().add(Ui.pechar());

        VBox paxinas = new VBox(18);
        paxinas.setAlignment(Pos.TOP_CENTER);
        paxinas.setPadding(new Insets(18));
        ScrollPane scroll = new ScrollPane(paxinas);
        scroll.setFitToWidth(true);
        scroll.setPrefSize(760, 640);
        scroll.setStyle("-fx-background: #8a8a8a; -fx-background-color: #8a8a8a;");

        ComboBox<PageOrientation> orientacion = new ComboBox<>();
        orientacion.getItems().addAll(PageOrientation.PORTRAIT, PageOrientation.LANDSCAPE);
        orientacion.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(PageOrientation o) {
                return o == PageOrientation.LANDSCAPE ? tr("Horizontal") : tr("Vertical");
            }

            @Override
            public PageOrientation fromString(String s) {
                return null;
            }
        });
        orientacion.setValue(orientacionInicial);
        Label info = new Label();
        Runnable debuxar = () -> Ui.safe(() -> {
            double[] area = areaPorDefecto(orientacion.getValue());
            List<Node> l = paxinador.paxinas(area[0], area[1]);
            paxinas.getChildren().clear();
            for (Node n : l) {
                paxinas.getChildren().add(folla(n, area[0], area[1]));
            }
            info.setText(l.isEmpty() ? tr("Non hai nada que imprimir.") : tr("{0} páxinas", l.size()));
        });
        orientacion.setOnAction(e -> debuxar.run());

        Button imprimir = Ui.boton(tr("Imprimir…"), gal.biblioteca.ui.Iconas.IMPRIMIR,
                () -> imprimir(paxinador, orientacion.getValue()));
        imprimir.getStyleClass().add("primario");
        HBox barra = new HBox(10, imprimir, new Label(tr("Orientación:")), orientacion, info);
        barra.setAlignment(Pos.CENTER_LEFT);
        barra.setPadding(new Insets(0, 0, 8, 0));

        BorderPane contido = new BorderPane(scroll);
        contido.setTop(barra);
        d.getDialogPane().setContent(contido);
        debuxar.run();
        d.showAndWait();
    }

    /** Páxina da vista previa: folla branca con sombra, a escala 0,9. */
    private static Node folla(Node paxina, double ancho, double alto) {
        preparar(paxina, ancho, alto);
        StackPane f = new StackPane(paxina);
        f.setPadding(new Insets(24));
        f.setStyle("-fx-background-color: white;");
        f.setEffect(new DropShadow(10, Color.rgb(0, 0, 0, 0.35)));
        f.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        Group g = new Group(f);
        g.getTransforms().add(new Scale(0.9, 0.9));
        return g;
    }

    private static double[] areaPorDefecto(PageOrientation o) {
        Printer p = Printer.getDefaultPrinter();
        if (p != null) {
            try {
                PageLayout pl = p.createPageLayout(Paper.A4, o, Printer.MarginType.DEFAULT);
                return new double[]{pl.getPrintableWidth(), pl.getPrintableHeight()};
            } catch (RuntimeException ignored) {
                // impresora sen A4: usar o tamaño propio
            }
        }
        return o == PageOrientation.LANDSCAPE ? new double[]{A4_ALTO, A4_ANCHO} : new double[]{A4_ANCHO, A4_ALTO};
    }

    private static void imprimir(Paxinador paxinador, PageOrientation orientacion) {
        PrinterJob job = PrinterJob.createPrinterJob();
        if (job == null) {
            Ui.aviso(tr("Non hai ningunha impresora dispoñible.\nInstale unha impresora (ou unha impresora PDF) no sistema."));
            return;
        }
        try {
            PageLayout base = job.getJobSettings().getPageLayout();
            job.getJobSettings().setPageLayout(job.getPrinter().createPageLayout(
                    base.getPaper(), orientacion, Printer.MarginType.DEFAULT));
        } catch (RuntimeException ignored) {
            // deixar a configuración da impresora
        }
        if (!job.showPrintDialog(Ui.owner())) {
            job.cancelJob();
            return;
        }
        PageLayout pl = job.getJobSettings().getPageLayout();
        List<Node> l = paxinador.paxinas(pl.getPrintableWidth(), pl.getPrintableHeight());
        boolean ok = true;
        for (Node n : l) {
            preparar(n, pl.getPrintableWidth(), pl.getPrintableHeight());
            if (!job.printPage(pl, n)) {
                ok = false;
                break;
            }
        }
        if (ok) {
            job.endJob();
        } else {
            job.cancelJob();
            Ui.aviso(tr("Non se puido imprimir: {0}", String.valueOf(job.getJobStatus())));
        }
    }

    /**
     * Os nodos fóra dunha escena non teñen CSS nin dimensións. Antes de imprimilos
     * metémolos nunha escena temporal e calculamos o seu deseño.
     */
    static void preparar(Node n, double ancho, double alto) {
        if (n.getScene() == null && n.getParent() == null) {
            Scene s = new Scene(new Group(n));
            s.getStylesheets().add(Impresion.class.getResource("/impresion.css").toExternalForm());
        }
        if (n instanceof Parent p) {
            p.applyCss();
        }
        if (n instanceof Region r) {
            r.setPrefSize(ancho, alto);
            r.setMinSize(ancho, alto);
            r.setMaxSize(ancho, alto);
            r.resize(ancho, alto);
        }
        if (n instanceof Parent p) {
            p.layout();
        }
    }
}
