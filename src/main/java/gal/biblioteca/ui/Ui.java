package gal.biblioteca.ui;

import static gal.biblioteca.i18n.I18n.tr;

import gal.biblioteca.db.DataException;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.stage.Window;

import gal.biblioteca.i18n.I18n;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

/** Utilidades comúns de interface. */
public final class Ui {

    public static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private static Window owner;

    private Ui() {
    }

    public static void setOwner(Window w) {
        owner = w;
    }

    public static Window owner() {
        return owner;
    }

    public static String data(LocalDate d) {
        return d == null ? "" : DATA.format(d);
    }

    /** Columna de texto a partir dun accesor. */
    public static <T> TableColumn<T, String> col(String titulo, Function<T, ?> f, double ancho) {
        TableColumn<T, String> c = new TableColumn<>(titulo);
        c.setCellValueFactory(cd -> {
            Object v = f.apply(cd.getValue());
            return new ReadOnlyObjectWrapper<>(v == null ? "" : String.valueOf(v));
        });
        c.setPrefWidth(ancho);
        return c;
    }

    /** Columna numérica (ordena como número). */
    public static <T> TableColumn<T, Number> colNum(String titulo, Function<T, Number> f, double ancho) {
        TableColumn<T, Number> c = new TableColumn<>(titulo);
        c.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<>(f.apply(cd.getValue())));
        c.setPrefWidth(ancho);
        c.setStyle("-fx-alignment: CENTER-RIGHT;");
        return c;
    }

    /** Columna de data (ordena cronoloxicamente, mostra dd/MM/aaaa). */
    public static <T> TableColumn<T, LocalDate> colData(String titulo, Function<T, LocalDate> f, double ancho) {
        TableColumn<T, LocalDate> c = new TableColumn<>(titulo);
        c.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<>(f.apply(cd.getValue())));
        c.setCellFactory(tc -> new javafx.scene.control.TableCell<>() {
            @Override
            protected void updateItem(LocalDate item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? "" : data(item));
            }
        });
        c.setComparator(Comparator.nullsLast(Comparator.naturalOrder()));
        c.setPrefWidth(ancho);
        return c;
    }

    /** Dobre clic ou Intro nunha fila. */
    public static <T> void onActivate(TableView<T> t, Consumer<T> accion) {
        t.setRowFactory(tv -> {
            TableRow<T> row = new TableRow<>();
            row.setOnMouseClicked(ev -> {
                if (ev.getClickCount() == 2 && !row.isEmpty()) {
                    accion.accept(row.getItem());
                }
            });
            return row;
        });
        t.setOnKeyPressed(ev -> {
            if (ev.getCode() == javafx.scene.input.KeyCode.ENTER && t.getSelectionModel().getSelectedItem() != null) {
                accion.accept(t.getSelectionModel().getSelectedItem());
            }
        });
    }

    /** Executa unha acción mostrando os erros nun diálogo. */
    public static void safe(Runnable r) {
        try {
            r.run();
        } catch (DataException e) {
            aviso(e.getMessage());
        } catch (RuntimeException e) {
            erro(e);
        }
    }

    public static void aviso(String msg) {
        Alert a = new Alert(Alert.AlertType.WARNING, msg, aceptar());
        a.initOwner(owner);
        a.setHeaderText(null);
        a.setTitle(tr("Aviso"));
        a.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        a.showAndWait();
    }

    public static void info(String msg) {
        Alert a = new Alert(Alert.AlertType.INFORMATION, msg, aceptar());
        a.initOwner(owner);
        a.setHeaderText(null);
        a.setTitle(tr("Información"));
        a.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        a.showAndWait();
    }

    public static void erro(Throwable e) {
        e.printStackTrace();
        String msg = e.getMessage() == null || e.getMessage().isBlank()
                ? e.getClass().getSimpleName()
                : e.getClass().getSimpleName() + ": " + e.getMessage();
        Alert a = new Alert(Alert.AlertType.ERROR, msg, aceptar());
        a.initOwner(owner);
        a.setHeaderText(tr("Produciuse un erro inesperado"));
        a.setTitle(tr("Erro"));
        a.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        a.showAndWait();
    }

    public static boolean confirmar(String msg) {
        ButtonType si = new ButtonType(tr("Si"), ButtonBar.ButtonData.YES);
        Alert a = new Alert(Alert.AlertType.CONFIRMATION, msg, si, new ButtonType(tr("Non"), ButtonBar.ButtonData.NO));
        a.initOwner(owner);
        a.setHeaderText(null);
        a.setTitle(tr("Confirmar"));
        a.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        Optional<ButtonType> r = a.showAndWait();
        return r.isPresent() && r.get() == si;
    }

    /** Botóns estándar no idioma do programa (os de JavaFX dependen do idioma do sistema). */
    public static ButtonType aceptar() {
        return new ButtonType(tr("Aceptar"), ButtonBar.ButtonData.OK_DONE);
    }

    public static ButtonType cancelar() {
        return new ButtonType(tr("Cancelar"), ButtonBar.ButtonData.CANCEL_CLOSE);
    }

    public static ButtonType pechar() {
        return new ButtonType(tr("Pechar"), ButtonBar.ButtonData.CANCEL_CLOSE);
    }

    /**
     * Lista despregable que garda os valores canónicos (en galego, como na base de datos)
     * pero os amosa traducidos. Se é editable, o texto escrito tradúcese de volta se coincide.
     */
    public static ComboBox<String> comboTraducido(String[] valores, boolean editable) {
        ComboBox<String> c = new ComboBox<>();
        c.getItems().addAll(valores);
        c.setEditable(editable);
        c.setConverter(new StringConverter<>() {
            @Override
            public String toString(String v) {
                return v == null ? "" : tr(v);
            }

            @Override
            public String fromString(String s) {
                return s == null || s.isBlank() ? null : I18n.canonico(s, valores);
            }
        });
        return c;
    }

    /** Valor actual dun comboTraducido (tamén se o usuario escribiu un texto propio). */
    public static String valor(ComboBox<String> c) {
        if (c.isEditable()) {
            String t = c.getEditor().getText();
            return c.getConverter().fromString(t);
        }
        return c.getValue();
    }

    public static Button boton(String texto, Runnable accion) {
        Button b = new Button(texto);
        b.setOnAction(e -> safe(accion));
        return b;
    }

    public static Button boton(String texto, Iconas icona, Runnable accion) {
        Button b = boton(texto, accion);
        b.setGraphic(icona.nodo());
        b.setGraphicTextGap(6);
        return b;
    }

    /** Botón con menú despregable (p. ex. «Imprimir ▾»). */
    public static javafx.scene.control.MenuButton menu(String texto, Iconas icona,
                                                      javafx.scene.control.MenuItem... items) {
        javafx.scene.control.MenuButton m = new javafx.scene.control.MenuButton(texto, icona.nodo());
        m.getItems().addAll(items);
        return m;
    }

    public static javafx.scene.control.MenuItem item(String texto, Runnable accion) {
        javafx.scene.control.MenuItem i = new javafx.scene.control.MenuItem(texto);
        i.setOnAction(e -> safe(accion));
        return i;
    }

    public static TextField campoBusca(String prompt, Runnable alCambiar) {
        TextField tf = new TextField();
        tf.setPromptText(prompt);
        tf.textProperty().addListener((o, a, n) -> alCambiar.run());
        HBox.setHgrow(tf, Priority.ALWAYS);
        return tf;
    }

    public static HBox barra(javafx.scene.Node... nodos) {
        HBox h = new HBox(8, nodos);
        h.setAlignment(Pos.CENTER_LEFT);
        h.setPadding(new Insets(8));
        return h;
    }

    public static Region espazo() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    public static Label titulo(String texto) {
        Label l = new Label(texto);
        l.getStyleClass().add("seccion");
        return l;
    }
}
