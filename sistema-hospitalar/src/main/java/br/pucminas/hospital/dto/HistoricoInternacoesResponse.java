package br.pucminas.hospital.dto;

import br.pucminas.hospital.model.Internacao;
import br.pucminas.hospital.model.Paciente;
import br.pucminas.hospital.model.TipoQuarto;
import java.time.LocalDate;
import java.util.List;

/** Histórico de internações de um paciente: entrada, saída e quarto de cada uma, da mais recente à mais antiga. */
public record HistoricoInternacoesResponse(
        Long pacienteId,
        String pacienteNome,
        int totalInternacoes,
        long totalDiasInternado,
        boolean internadoAtualmente,
        List<Item> internacoes) {

    public record Item(
            Long id,
            LocalDate dataEntrada,
            LocalDate dataSaida,
            LocalDate dataPrevistaAlta,
            Long quartoId,
            int quartoNumero,
            int quartoAndar,
            TipoQuarto quartoTipo,
            String profissionalNome,
            long dias,
            boolean ativa) {

        static Item de(Internacao internacao, LocalDate hoje) {
            return new Item(
                    internacao.getId(),
                    internacao.getDataEntrada(),
                    internacao.getDataEfetivaAlta(),
                    internacao.getDataPrevistaAlta(),
                    internacao.getQuarto().getId(),
                    internacao.getQuarto().getNumero(),
                    internacao.getQuarto().getAndar(),
                    internacao.getQuarto().getTipo(),
                    internacao.getProfissionalResponsavel().getNome(),
                    internacao.diasDePermanencia(hoje),
                    internacao.estaAtiva());
        }
    }

    public static HistoricoInternacoesResponse de(Paciente paciente, List<Internacao> internacoes, LocalDate hoje) {
        List<Item> itens = internacoes.stream().map(internacao -> Item.de(internacao, hoje)).toList();
        return new HistoricoInternacoesResponse(
                paciente.getId(),
                paciente.getNome(),
                itens.size(),
                itens.stream().mapToLong(Item::dias).sum(),
                itens.stream().anyMatch(Item::ativa),
                itens);
    }
}
