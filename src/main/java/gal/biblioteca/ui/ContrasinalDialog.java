package gal.biblioteca.ui;

import static gal.biblioteca.i18n.I18n.tr;

import gal.biblioteca.auth.Contrasinal;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;

/**
 * Pide un contrasinal novo (dúas veces) e, opcionalmente, o actual.
 * Resultado: {actual (ou null), novo}.
 */
public class ContrasinalDialog extends Dialog<char[][]> {

    public ContrasinalDialog(String titulo, String cabeceira, boolean pedirActual) {
        setTitle(titulo);
        setHeaderText(cabeceira);
        initOwner(Ui.owner());
        setGraphic(Iconas.CHAVE.nodo(32));

        Formulario f = new Formulario();
        PasswordField actual = new PasswordField();
        if (pedirActual) {
            f.engadir(tr("Contrasinal actual"), actual);
        }
        PasswordField novo = f.engadir(tr("Novo contrasinal"), new PasswordField());
        PasswordField repetir = f.engadir(tr("Repita o novo"), new PasswordField());
        Label axuda = new Label(tr("Mínimo {0} caracteres, con letras e números.", Contrasinal.LONXITUDE_MINIMA));
        axuda.getStyleClass().add("axuda");
        f.engadir("", axuda);

        ButtonType ok = new ButtonType(tr("Gardar"), ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(ok, Ui.cancelar());
        getDialogPane().setContent(f);
        getDialogPane().lookupButton(ok).disableProperty().bind(novo.textProperty().isEmpty()
                .or(pedirActual ? actual.textProperty().isEmpty() : novo.textProperty().isEmpty()));
        getDialogPane().lookupButton(ok).addEventFilter(ActionEvent.ACTION, ev -> {
            if (!novo.getText().equals(repetir.getText())) {
                Ui.aviso(tr("Os contrasinais novos non coinciden."));
                ev.consume();
                return;
            }
            String erro = Contrasinal.validar(novo.getText().toCharArray());
            if (erro != null) {
                Ui.aviso(erro);
                ev.consume();
            }
        });
        Platform.runLater(pedirActual ? actual::requestFocus : novo::requestFocus);
        setResultConverter(bt -> bt == ok
                ? new char[][]{pedirActual ? actual.getText().toCharArray() : null, novo.getText().toCharArray()}
                : null);
    }
}
