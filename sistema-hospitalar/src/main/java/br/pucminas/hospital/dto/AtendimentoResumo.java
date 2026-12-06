package br.pucminas.hospital.dto;

import br.pucminas.hospital.model.Atendimento;
import br.pucminas.hospital.model.AtendimentoEmergencia;
import br.pucminas.hospital.model.ConsultaEspecializada;
import br.pucminas.hospital.model.ConsultaRotina;
import br.pucminas.hospital.model.Modalidade;
import br.pucminas.hospital.model.PrioridadeEmergencia;
import br.pucminas.hospital.model.ProcedimentoCirurgico;
import br.pucminas.hospital.service.CriteriosDeAtendimento;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDate;
import java.time.LocalTime;

/** Visão comum de qualquer modalidade de atendimento, usada nos filtros. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AtendimentoResumo(
        Long id,
        Modalidade modalidade,
        Long pacienteId,
        String pacienteNome,
        Long profissionalId,
        String profissionalNome,
        LocalDate data,
        LocalTime horario,
        String situacao,
        PrioridadeEmergencia prioridade,
        String detalhe) {

    public static AtendimentoResumo de(Atendimento atendimento) {
        PrioridadeEmergencia prioridade = null;
        String detalhe = null;
        if (atendimento instanceof ConsultaRotina rotina) {
            detalhe = rotina.getMotivo();
        } else if (atendimento instanceof ConsultaEspecializada especializada) {
            detalhe = especializada.getEspecialidade();
        } else if (atendimento instanceof AtendimentoEmergencia emergencia) {
            prioridade = emergencia.getPrioridade();
            detalhe = emergencia.getQueixa();
        } else if (atendimento instanceof ProcedimentoCirurgico procedimento) {
            detalhe = procedimento.getTipoCirurgia();
        }
        return new AtendimentoResumo(
                atendimento.getId(),
                CriteriosDeAtendimento.MODALIDADE.apply(atendimento),
                atendimento.getPaciente().getId(),
                atendimento.getPaciente().getNome(),
                atendimento.getProfissional().getId(),
                atendimento.getProfissional().getNome(),
                atendimento.getData(),
                atendimento.getHorario(),
                CriteriosDeAtendimento.SITUACAO.apply(atendimento),
                prioridade,
                detalhe);
    }
}
