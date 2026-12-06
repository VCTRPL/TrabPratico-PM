package br.pucminas.hospital.service;

import br.pucminas.hospital.dto.ConsultasRealizadasResponse;
import br.pucminas.hospital.dto.IndicadorProfissionalResponse;
import br.pucminas.hospital.exception.RegraNegocioException;
import br.pucminas.hospital.model.Atendimento;
import br.pucminas.hospital.model.Modalidade;
import br.pucminas.hospital.model.ProfissionalSaude;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Indicadores do hospital, calculados com streams: os atendimentos vêm do {@link FiltroDeAtendimentos} e são
 * agrupados com {@link Collectors#groupingBy} usando as {@link Function} de {@link CriteriosDeAtendimento}.
 * Atendimentos cancelados não entram nas contagens.
 */
@Service
@Transactional(readOnly = true)
public class IndicadorService {

    private final FiltroDeAtendimentos filtro;

    public IndicadorService(FiltroDeAtendimentos filtro) {
        this.filtro = filtro;
    }

    /** Consultas realizadas (situação CONCLUIDA) com data entre {@code inicio} e {@code fim}, inclusive. */
    public ConsultasRealizadasResponse consultasRealizadas(LocalDate inicio, LocalDate fim) {
        if (inicio == null || fim == null) {
            throw new RegraNegocioException("Informe o início e o fim do período.");
        }
        exigirPeriodoValido(inicio, fim);
        List<Atendimento> realizadas = filtro.filtrar(
                CriteriosDeAtendimento.consultaRealizada().and(CriteriosDeAtendimento.noPeriodo(inicio, fim)));

        Map<Modalidade, Long> porModalidade = contarPorModalidade(realizadas);
        porModalidade.keySet().removeIf(modalidade -> !modalidade.ehConsulta());
        Map<LocalDate, Long> porDia = realizadas.stream()
                .collect(Collectors.groupingBy(Atendimento::getData, TreeMap::new, Collectors.counting()));

        return new ConsultasRealizadasResponse(inicio, fim, realizadas.size(), porModalidade, porDia);
    }

    /** Quantidade de atendimentos de cada modalidade; modalidades sem atendimento aparecem com zero. */
    public Map<Modalidade, Long> atendimentosPorModalidade(LocalDate inicio, LocalDate fim) {
        return contarPorModalidade(filtro.filtrar(efetivosNoPeriodo(inicio, fim)));
    }

    /** Atendimentos por profissional, do que mais atendeu para o que menos atendeu. */
    public List<IndicadorProfissionalResponse> atendimentosPorProfissional(LocalDate inicio, LocalDate fim) {
        Function<Atendimento, Long> idDoProfissional = atendimento -> atendimento.getProfissional().getId();
        Map<Long, List<Atendimento>> porProfissional = filtro.filtrar(efetivosNoPeriodo(inicio, fim)).stream()
                .collect(Collectors.groupingBy(idDoProfissional));

        return porProfissional.values().stream()
                .map(IndicadorService::resumirProfissional)
                .sorted(Comparator.comparingLong(IndicadorProfissionalResponse::total).reversed()
                        .thenComparing(IndicadorProfissionalResponse::profissionalNome))
                .toList();
    }

    private static IndicadorProfissionalResponse resumirProfissional(List<Atendimento> atendimentos) {
        ProfissionalSaude profissional = atendimentos.get(0).getProfissional();
        Map<Modalidade, Long> porModalidade = atendimentos.stream()
                .collect(Collectors.groupingBy(
                        CriteriosDeAtendimento.MODALIDADE, () -> new EnumMap<>(Modalidade.class),
                        Collectors.counting()));
        return new IndicadorProfissionalResponse(
                profissional.getId(), profissional.getNome(), profissional.getTipo(),
                atendimentos.size(), porModalidade);
    }

    private static Map<Modalidade, Long> contarPorModalidade(List<Atendimento> atendimentos) {
        Map<Modalidade, Long> contagem = atendimentos.stream()
                .collect(Collectors.groupingBy(
                        CriteriosDeAtendimento.MODALIDADE, () -> new EnumMap<>(Modalidade.class),
                        Collectors.counting()));
        Arrays.stream(Modalidade.values()).forEach(modalidade -> contagem.putIfAbsent(modalidade, 0L));
        return contagem;
    }

    private static Predicate<Atendimento> efetivosNoPeriodo(LocalDate inicio, LocalDate fim) {
        exigirPeriodoValido(inicio, fim);
        return CriteriosDeAtendimento.cancelado().negate().and(CriteriosDeAtendimento.noPeriodo(inicio, fim));
    }

    private static void exigirPeriodoValido(LocalDate inicio, LocalDate fim) {
        if (inicio != null && fim != null && fim.isBefore(inicio)) {
            throw new RegraNegocioException("A data final do período não pode ser anterior à inicial.");
        }
    }
}
