package gal.biblioteca.ui;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;

/** GridPane de dúas columnas etiqueta/campo para os diálogos. */
public class Formulario extends GridPane {

    private int fila = 0;

    public Formulario() {
        setHgap(10);
        setVgap(8);
        setPadding(new Insets(12));
        ColumnConstraints c1 = new ColumnConstraints();
        c1.setMinWidth(130);
        ColumnConstraints c2 = new ColumnConstraints();
        c2.setHgrow(Priority.ALWAYS);
        c2.setMinWidth(320);
        getColumnConstraints().addAll(c1, c2);
    }

    public <T extends Node> T engadir(String etiqueta, T campo) {
        Label l = new Label(etiqueta);
        add(l, 0, fila);
        add(campo, 1, fila);
        fila++;
        return campo;
    }
}
