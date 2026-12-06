package br.pucminas.hospital.service;

import br.pucminas.hospital.exception.AtendimentoIndisponivelException;
import br.pucminas.hospital.model.Atendimento;
import br.pucminas.hospital.model.AtendimentoEmergencia;
import br.pucminas.hospital.model.ProcedimentoCirurgico;
import br.pucminas.hospital.repository.AtendimentoRepository;
import br.pucminas.hospital.repository.ProcedimentoCirurgicoRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Concentra as regras de choque de horário de um agendamento:
 * <ul>
 *   <li>o profissional não pode ter dois atendimentos no mesmo horário;</li>
 *   <li>o paciente não pode ter dois atendimentos ao mesmo tempo;</li>
 *   <li>a sala cirúrgica não pode ser reservada duas vezes no mesmo período.</li>
 * </ul>
 * Cada atendimento ocupa o período [início, fim) e os cancelados não contam. Ao reagendar, o próprio
 * atendimento é ignorado na comparação.
 */
@Component
public class VerificadorDeAgenda implements AgendaProfissional {

    private final AtendimentoRepository atendimentos;
    private final ProcedimentoCirurgicoRepository procedimentos;

    public VerificadorDeAgenda(AtendimentoRepository atendimentos, ProcedimentoCirurgicoRepository procedimentos) {
        this.atendimentos = atendimentos;
        this.procedimentos = procedimentos;
    }

    /** Lança {@link AtendimentoIndisponivelException} se o atendimento chocar com outro já marcado. */
    @Transactional(readOnly = true)
    public void exigirDisponibilidade(Atendimento novo) {
        LocalDateTime inicio = novo.getInicio();
        LocalDateTime fim = novo.getFim();
        LocalDate de = inicio.toLocalDate().minusDays(1);
        LocalDate ate = fim.toLocalDate();

        if (haConflito(atendimentos.findByProfissionalIdAndDataBetween(novo.getProfissional().getId(), de, ate),
                novo, inicio, fim)) {
            throw new AtendimentoIndisponivelException("O profissional " + novo.getProfissional().getNome()
                    + " já possui um atendimento nesse horário.");
        }
        // A emergência é registrada na hora e não pode ser recusada por causa de outro compromisso do paciente.
        if (!(novo instanceof AtendimentoEmergencia)
                && haConflito(atendimentos.findByPacienteIdAndDataBetween(novo.getPaciente().getId(), de, ate),
                        novo, inicio, fim)) {
            throw new AtendimentoIndisponivelException("O paciente " + novo.getPaciente().getNome()
                    + " já possui um atendimento nesse horário.");
        }
        if (novo instanceof ProcedimentoCirurgico cirurgia && cirurgia.getSala() != null
                && haConflito(procedimentos.findBySalaIdAndDataBetween(cirurgia.getSala().getId(), de, ate),
                        novo, inicio, fim)) {
            throw new AtendimentoIndisponivelException("A sala cirúrgica " + cirurgia.getSala().getNome()
                    + " já está reservada nesse período.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean estaLivre(Long profissionalId, LocalDate data, LocalTime horario) {
        LocalDateTime instante = LocalDateTime.of(data, horario);
        return atendimentos.findByProfissionalIdAndDataBetween(profissionalId, data.minusDays(1), data).stream()
                .noneMatch(atendimento -> atendimento.ocupaOInstante(instante));
    }

    private static boolean haConflito(
            List<? extends Atendimento> existentes, Atendimento novo, LocalDateTime inicio, LocalDateTime fim) {
        return existentes.stream()
                .filter(existente -> novo.getId() == null || !Objects.equals(existente.getId(), novo.getId()))
                .anyMatch(existente -> existente.conflitaCom(inicio, fim));
    }
}
