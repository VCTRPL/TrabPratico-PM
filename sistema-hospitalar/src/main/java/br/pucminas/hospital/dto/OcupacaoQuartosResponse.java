package br.pucminas.hospital.dto;

import br.pucminas.hospital.model.TipoQuarto;
import java.util.Map;

/**
 * Indicadores de ocupação dos quartos. Um quarto conta como disponível enquanto tiver ao menos uma vaga e como
 * ocupado quando atinge a capacidade máxima.
 */
public record OcupacaoQuartosResponse(
        long totalQuartos,
        long quartosDisponiveis,
        long quartosOcupados,
        int capacidadeTotal,
        int leitosOcupados,
        int leitosLivres,
        double taxaOcupacao,
        Map<TipoQuarto, PorTipo> porTipo) {

    public record PorTipo(long quartos, long disponiveis, long ocupados, int leitosLivres) {
    }
}
