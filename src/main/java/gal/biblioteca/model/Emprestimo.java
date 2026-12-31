package gal.biblioteca.model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public record Emprestimo(
        long id,
        long exemplarId,
        String rexistro,
        String titulo,
        long lectorId,
        String lectorNumero,
        String lectorNome,
        String lectorCurso,
        LocalDate dataEmprestimo,
        LocalDate dataPrevista,
        LocalDate dataDevolucion,
        int renovacions) {

    public boolean aberto() {
        return dataDevolucion == null;
    }

    public boolean vencido() {
        return aberto() && dataPrevista.isBefore(LocalDate.now());
    }

    public long diasAtraso() {
        return vencido() ? ChronoUnit.DAYS.between(dataPrevista, LocalDate.now()) : 0;
    }
}
