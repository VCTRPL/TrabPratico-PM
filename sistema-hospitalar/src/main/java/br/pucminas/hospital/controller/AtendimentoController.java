package br.pucminas.hospital.controller;

import br.pucminas.hospital.dto.AtendimentoResumo;
import br.pucminas.hospital.exception.RegraNegocioException;
import br.pucminas.hospital.model.Atendimento;
import br.pucminas.hospital.model.Modalidade;
import br.pucminas.hospital.service.CriteriosDeAtendimento;
import br.pucminas.hospital.service.FiltroDeAtendimentos;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Predicate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Busca de atendimentos de todas as modalidades. Cada parâmetro informado vira um {@link Predicate}, e todos
 * são combinados com {@code and} antes de chamar o filtro genérico.
 */
@RestController
@RequestMapping("/atendimentos")
public class AtendimentoController {

    private final FiltroDeAtendimentos filtro;

    public AtendimentoController(FiltroDeAtendimentos filtro) {
        this.filtro = filtro;
    }

    /**
     * Exemplos: {@code ?pacienteId=1} (atendimentos de um paciente),
     * {@code ?profissionalId=2&modalidade=ROTINA&modalidade=ESPECIALIZADA} (consultas por profissional),
     * {@code ?situacao=AGENDADA} (atendimentos por situação).
     */
    @GetMapping
    public List<AtendimentoResumo> filtrar(
            @RequestParam(required = false) Long pacienteId,
            @RequestParam(required = false) Long profissionalId,
            @RequestParam(required = false) List<Modalidade> modalidade,
            @RequestParam(required = false) String situacao,
            @RequestParam(required = false) LocalDate inicio,
            @RequestParam(required = false) LocalDate fim) {
        Predicate<Atendimento> criterio = montarCriterio(pacienteId, profissionalId, modalidade, situacao, inicio, fim);
        return filtro.filtrar(criterio, AtendimentoResumo::de);
    }

    /** Emergências ordenadas por prioridade (CRITICA primeiro). Ex.: {@code ?situacao=AGUARDANDO} para a fila. */
    @GetMapping("/emergencias")
    public List<AtendimentoResumo> emergenciasPorPrioridade(
            @RequestParam(required = false) String situacao,
            @RequestParam(required = false) Long profissionalId) {
        Predicate<Atendimento> criterio = montarCriterio(null, profissionalId, null, situacao, null, null);
        return filtro.emergenciasPorPrioridade(criterio, AtendimentoResumo::de);
    }

    static Predicate<Atendimento> montarCriterio(
            Long pacienteId, Long profissionalId, List<Modalidade> modalidades, String situacao,
            LocalDate inicio, LocalDate fim) {
        if (inicio != null && fim != null && fim.isBefore(inicio)) {
            throw new RegraNegocioException("A data final do período não pode ser anterior à inicial.");
        }
        Predicate<Atendimento> criterio = CriteriosDeAtendimento.todos();
        if (pacienteId != null) {
            criterio = criterio.and(CriteriosDeAtendimento.doPaciente(pacienteId));
        }
        if (profissionalId != null) {
            criterio = criterio.and(CriteriosDeAtendimento.doProfissional(profissionalId));
        }
        if (modalidades != null && !modalidades.isEmpty()) {
            criterio = criterio.and(CriteriosDeAtendimento.daModalidade(modalidades));
        }
        if (situacao != null && !situacao.isBlank()) {
            criterio = criterio.and(CriteriosDeAtendimento.naSituacao(situacao));
        }
        if (inicio != null || fim != null) {
            criterio = criterio.and(CriteriosDeAtendimento.noPeriodo(inicio, fim));
        }
        return criterio;
    }
}
