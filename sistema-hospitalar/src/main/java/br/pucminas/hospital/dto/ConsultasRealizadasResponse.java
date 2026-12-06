package br.pucminas.hospital.dto;

import br.pucminas.hospital.model.Modalidade;
import java.time.LocalDate;
import java.util.Map;

/** Consultas concluídas no período: o total, a divisão entre rotina e especializada, e a contagem por dia. */
public record ConsultasRealizadasResponse(
        LocalDate inicio,
        LocalDate fim,
        long total,
        Map<Modalidade, Long> porModalidade,
        Map<LocalDate, Long> porDia) {
}
