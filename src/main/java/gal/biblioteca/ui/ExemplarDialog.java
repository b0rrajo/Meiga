package gal.biblioteca.ui;

import static gal.biblioteca.i18n.I18n.tr;

import gal.biblioteca.model.Exemplar;
import javafx.application.Platform;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.TextField;

/** Alta ou edición dun exemplar: devolve {rexistro, signatura, localización}. */
public class ExemplarDialog extends Dialog<String[]> {

    public ExemplarDialog(Exemplar e, String rexistroSuxerido, String signaturaSuxerida) {
        boolean novo = e == null;
        setTitle(novo ? tr("Novo exemplar") : tr("Editar exemplar"));
        setHeaderText(null);
        initOwner(Ui.owner());

        Formulario form = new Formulario();
        TextField rexistro = form.engadir(tr("Nº de rexistro *"), new TextField(novo ? rexistroSuxerido : e.rexistro()));
        TextField signatura = form.engadir(tr("Signatura"), new TextField(novo ? signaturaSuxerida : e.signatura()));
        TextField localizacion = form.engadir(tr("Localización"), new TextField(novo ? "" : e.localizacion()));

        ButtonType ok = new ButtonType(tr("Gardar"), ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(ok, Ui.cancelar());
        getDialogPane().setContent(form);
        getDialogPane().lookupButton(ok).disableProperty().bind(rexistro.textProperty().isEmpty());
        Platform.runLater(() -> {
            rexistro.requestFocus();
            rexistro.selectAll();
        });
        setResultConverter(bt -> bt == ok
                ? new String[]{rexistro.getText(), signatura.getText(), localizacion.getText()}
                : null);
    }
}
