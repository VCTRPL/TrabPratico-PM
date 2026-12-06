package br.pucminas.hospital.dto;

import br.pucminas.hospital.model.Modalidade;
import br.pucminas.hospital.model.TipoProfissional;
import java.util.Map;

public record IndicadorProfissionalResponse(
        Long profissionalId,
        String profissionalNome,
        TipoProfissional tipo,
        long total,
        Map<Modalidade, Long> porModalidade) {
}
