package br.pucminas.hospital.dto;

import br.pucminas.hospital.model.ProcedimentoCirurgico;
import br.pucminas.hospital.model.StatusProcedimento;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** {@code salaId} e {@code salaNome} ficam nulos quando o procedimento não tem sala reservada. */
public record ProcedimentoResponse(
        Long id,
        Long cirurgiaoId,
        String cirurgiaoNome,
        Long pacienteId,
        String pacienteNome,
        LocalDate data,
        LocalTime horario,
        String descricao,
        String tipoCirurgia,
        StatusProcedimento status,
        String observacoesPreOperatorias,
        String observacoesPosOperatorias,
        LocalDateTime inicioPrevisto,
        LocalDateTime terminoPrevisto,
        LocalDateTime inicioEfetivo,
        LocalDateTime terminoEfetivo,
        Long salaId,
        String salaNome) {

    public static ProcedimentoResponse de(ProcedimentoCirurgico procedimento) {
        return new ProcedimentoResponse(
                procedimento.getId(),
                procedimento.getProfissional().getId(),
                procedimento.getProfissional().getNome(),
                procedimento.getPaciente().getId(),
                procedimento.getPaciente().getNome(),
                procedimento.getData(),
                procedimento.getHorario(),
                procedimento.getDescricao(),
                procedimento.getTipoCirurgia(),
                procedimento.getStatus(),
                procedimento.getObservacoesPreOperatorias(),
                procedimento.getObservacoesPosOperatorias(),
                procedimento.getInicioPrevisto(),
                procedimento.getTerminoPrevisto(),
                procedimento.getInicioEfetivo(),
                procedimento.getTerminoEfetivo(),
                procedimento.getSala() == null ? null : procedimento.getSala().getId(),
                procedimento.getSala() == null ? null : procedimento.getSala().getNome());
    }
}
