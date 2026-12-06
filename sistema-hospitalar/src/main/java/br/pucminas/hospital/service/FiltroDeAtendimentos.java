package br.pucminas.hospital.service;

import br.pucminas.hospital.model.Atendimento;
import br.pucminas.hospital.model.AtendimentoEmergencia;
import br.pucminas.hospital.repository.AtendimentoRepository;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ponto único de busca de atendimentos: recebe o critério como {@link Predicate} e a ordem como
 * {@link Comparator}. Os critérios prontos ficam em {@link CriteriosDeAtendimento} e podem ser combinados,
 * por exemplo {@code doPaciente(1L).and(naSituacao("AGENDADA"))}.
 */
@Service
@Transactional(readOnly = true)
public class FiltroDeAtendimentos {

    private final AtendimentoRepository atendimentos;

    public FiltroDeAtendimentos(AtendimentoRepository atendimentos) {
        this.atendimentos = atendimentos;
    }

    /** Atendimentos que satisfazem o critério, em ordem cronológica. */
    public List<Atendimento> filtrar(Predicate<Atendimento> criterio) {
        return filtrar(criterio, CriteriosDeAtendimento.CRONOLOGICA);
    }

    public List<Atendimento> filtrar(Predicate<Atendimento> criterio, Comparator<? super Atendimento> ordem) {
        return atendimentos.findAll().stream()
                .filter(criterio)
                .sorted(ordem)
                .toList();
    }

    /**
     * Filtra e já converte cada atendimento com {@code conversor} dentro da transação, para que paciente e
     * profissional (carregados sob demanda) possam ser lidos.
     */
    public <R> List<R> filtrar(Predicate<Atendimento> criterio, Function<? super Atendimento, R> conversor) {
        return filtrar(criterio).stream().<R>map(conversor).toList();
    }

    public <R> List<R> emergenciasPorPrioridade(
            Predicate<Atendimento> criterio, Function<? super AtendimentoEmergencia, R> conversor) {
        return emergenciasPorPrioridade(criterio).stream().<R>map(conversor).toList();
    }

    /** Emergências que satisfazem o critério, da prioridade mais alta para a mais baixa. */
    public List<AtendimentoEmergencia> emergenciasPorPrioridade(Predicate<Atendimento> criterio) {
        return atendimentos.findAll().stream()
                .filter(criterio)
                .filter(AtendimentoEmergencia.class::isInstance)
                .map(AtendimentoEmergencia.class::cast)
                .sorted(CriteriosDeAtendimento.POR_PRIORIDADE)
                .toList();
    }
}
