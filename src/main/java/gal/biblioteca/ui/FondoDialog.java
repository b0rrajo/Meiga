package gal.biblioteca.ui;

import static gal.biblioteca.i18n.I18n.tr;

import gal.biblioteca.model.Fondo;
import gal.biblioteca.util.Texto;
import javafx.application.Platform;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

/** Alta e edición dun rexistro bibliográfico. */
public class FondoDialog extends Dialog<FondoDialog.Resultado> {

    public record Resultado(Fondo fondo, int copias, String signatura, String localizacion) {
    }

    public FondoDialog(Fondo f) {
        boolean novo = f == null;
        setTitle(novo ? tr("Novo rexistro bibliográfico") : tr("Editar rexistro bibliográfico"));
        setHeaderText(novo ? tr("Catalogación dunha nova obra") : f.titulo());
        initOwner(Ui.owner());
        setResizable(true);

        Formulario form = new Formulario();
        TextField titulo = form.engadir(tr("Título *"), new TextField());
        TextField autor = form.engadir(tr("Autor"), new TextField());
        autor.setPromptText(tr("Apelidos, Nome"));
        TextField editorial = form.engadir(tr("Editorial"), new TextField());
        TextField lugar = form.engadir(tr("Lugar de edición"), new TextField());
        TextField ano = form.engadir(tr("Ano"), new TextField());
        TextField isbn = form.engadir(tr("ISBN"), new TextField());
        TextField cdu = form.engadir(tr("CDU"), new TextField());
        cdu.setPromptText(tr("p. ex. 821.134.4-3"));
        TextField materia = form.engadir(tr("Materias"), new TextField());
        materia.setPromptText(tr("separadas por comas"));
        TextField idioma = form.engadir(tr("Idioma"), new TextField());
        ComboBox<String> tipo = form.engadir(tr("Tipo de documento"), Ui.comboTraducido(Fondo.TIPOS, false));
        TextArea notas = form.engadir(tr("Notas"), new TextArea());
        notas.setPrefRowCount(3);
        notas.setWrapText(true);

        Spinner<Integer> copias = new Spinner<>(0, 200, 1);
        TextField signatura = new TextField();
        TextField localizacion = new TextField();
        if (novo) {
            form.engadir(tr("Exemplares a crear"), copias);
            form.engadir(tr("Signatura"), signatura);
            form.engadir(tr("Localización"), localizacion);
            signatura.setPromptText(tr("Xérase a partir da CDU, autor e título"));
            Runnable sig = () -> signatura.setPromptText(
                    tr("Suxestión: {0}", Texto.signatura(cdu.getText(), autor.getText(), titulo.getText())));
            titulo.textProperty().addListener((o, a, n) -> sig.run());
            autor.textProperty().addListener((o, a, n) -> sig.run());
            cdu.textProperty().addListener((o, a, n) -> sig.run());
            tipo.setValue("Libro");
            // Idioma por defecto dos libros: o do programa, no propio idioma (Español, Galego, Català...)
            idioma.setText(gal.biblioteca.i18n.I18n.actual().nome.split(" /")[0]);
        } else {
            titulo.setText(f.titulo());
            autor.setText(f.autor());
            editorial.setText(f.editorial());
            lugar.setText(f.lugar());
            ano.setText(f.ano() == null ? "" : String.valueOf(f.ano()));
            isbn.setText(f.isbn());
            cdu.setText(f.cdu());
            materia.setText(f.materia());
            idioma.setText(f.idioma());
            if (f.tipo() != null && !tipo.getItems().contains(f.tipo())) {
                tipo.getItems().add(f.tipo());
            }
            tipo.setValue(f.tipo());
            notas.setText(f.notas());
        }

        ButtonType gardar = new ButtonType(tr("Gardar"), ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(gardar, Ui.cancelar());
        getDialogPane().setContent(form);
        getDialogPane().lookupButton(gardar).disableProperty().bind(titulo.textProperty().isEmpty());
        // Validación do ano antes de pechar
        getDialogPane().lookupButton(gardar).addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
            String a = ano.getText().trim();
            if (!a.isEmpty() && !a.matches("\\d{1,4}")) {
                Ui.aviso(tr("O ano debe ser un número (p. ex. 2019)."));
                ev.consume();
            }
        });
        Platform.runLater(titulo::requestFocus);

        setResultConverter(bt -> {
            if (bt != gardar) {
                return null;
            }
            String a = ano.getText().trim();
            Fondo r = new Fondo(novo ? 0 : f.id(), titulo.getText(), autor.getText(), editorial.getText(),
                    lugar.getText(), a.isEmpty() ? null : Integer.valueOf(a), isbn.getText(), cdu.getText(),
                    materia.getText(), idioma.getText(), tipo.getValue(), notas.getText(),
                    novo ? null : f.dataAlta(), 0, 0);
            String s = Texto.baleiro(signatura.getText())
                    ? Texto.signatura(cdu.getText(), autor.getText(), titulo.getText())
                    : signatura.getText();
            return new Resultado(r, novo ? copias.getValue() : 0, s, localizacion.getText());
        });
    }
}
