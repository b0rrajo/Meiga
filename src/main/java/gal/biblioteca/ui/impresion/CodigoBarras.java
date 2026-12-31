package gal.biblioteca.ui.impresion;

import gal.biblioteca.util.Code128;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;

/** Código de barras Code 128 debuxado con rectángulos (vectorial: imprime nítido). */
public final class CodigoBarras {

    private CodigoBarras() {
    }

    /**
     * @param texto       contido do código
     * @param anchoMaximo ancho dispoñible en puntos; o módulo axústase (entre 0,6 e 2 pt)
     * @param alto        alto das barras en puntos
     * @param conTexto    se se escribe o texto debaixo
     */
    public static Node nodo(String texto, double anchoMaximo, double alto, boolean conTexto) {
        String t = Code128.limpar(texto);
        if (t.isEmpty()) {
            return new Group();
        }
        int[] anchos = Code128.anchos(t);
        int total = Code128.modulos(t) + 20; // 10 módulos de zona silenciosa a cada lado
        double modulo = Math.max(0.6, Math.min(2.0, anchoMaximo / total));
        Group barras = new Group();
        // Fondo branco que garante as zonas silenciosas
        Rectangle fondo = new Rectangle(0, 0, total * modulo, alto);
        fondo.setFill(Color.WHITE);
        barras.getChildren().add(fondo);
        double x = 10 * modulo;
        for (int i = 0; i < anchos.length; i++) {
            double w = anchos[i] * modulo;
            if (i % 2 == 0) {
                Rectangle r = new Rectangle(x, 0, w, alto);
                r.setFill(Color.BLACK);
                barras.getChildren().add(r);
            }
            x += w;
        }
        if (!conTexto) {
            return barras;
        }
        Label l = new Label(t);
        l.setFont(Font.font("Monospaced", Math.max(6, Math.min(11, alto / 3))));
        l.setTextFill(Color.BLACK);
        VBox v = new VBox(1, barras, l);
        v.setAlignment(Pos.CENTER);
        return v;
    }
}
