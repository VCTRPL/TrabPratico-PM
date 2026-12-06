package br.pucminas.hospital.controller;

import br.pucminas.hospital.dto.ConsultasRealizadasResponse;
import br.pucminas.hospital.dto.IndicadorProfissionalResponse;
import br.pucminas.hospital.model.Modalidade;
import br.pucminas.hospital.service.IndicadorService;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Indicadores do hospital. O período ({@code inicio} e {@code fim}, no formato AAAA-MM-DD) é inclusivo. */
@RestController
@RequestMapping("/indicadores")
public class IndicadorController {

    private final IndicadorService service;

    public IndicadorController(IndicadorService service) {
        this.service = service;
    }

    @GetMapping("/consultas-realizadas")
    public ConsultasRealizadasResponse consultasRealizadas(@RequestParam LocalDate inicio, @RequestParam LocalDate fim) {
        return service.consultasRealizadas(inicio, fim);
    }

    @GetMapping("/atendimentos-por-modalidade")
    public Map<Modalidade, Long> atendimentosPorModalidade(
            @RequestParam(required = false) LocalDate inicio, @RequestParam(required = false) LocalDate fim) {
        return service.atendimentosPorModalidade(inicio, fim);
    }

    @GetMapping("/atendimentos-por-profissional")
    public List<IndicadorProfissionalResponse> atendimentosPorProfissional(
            @RequestParam(required = false) LocalDate inicio, @RequestParam(required = false) LocalDate fim) {
        return service.atendimentosPorProfissional(inicio, fim);
    }
}
