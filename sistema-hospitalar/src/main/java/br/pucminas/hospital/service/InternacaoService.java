package br.pucminas.hospital.service;

import br.pucminas.hospital.dto.HistoricoInternacoesResponse;
import br.pucminas.hospital.dto.InternacaoAtualizacaoRequest;
import br.pucminas.hospital.dto.InternacaoRequest;
import br.pucminas.hospital.dto.InternacaoResponse;
import br.pucminas.hospital.exception.ConflitoException;
import br.pucminas.hospital.exception.QuartoSemVagasException;
import br.pucminas.hospital.exception.RecursoNaoEncontradoException;
import br.pucminas.hospital.model.Internacao;
import br.pucminas.hospital.model.Paciente;
import br.pucminas.hospital.model.ProfissionalSaude;
import br.pucminas.hospital.model.Quarto;
import br.pucminas.hospital.repository.InternacaoRepository;
import br.pucminas.hospital.repository.PacienteRepository;
import br.pucminas.hospital.repository.ProfissionalSaudeRepository;
import br.pucminas.hospital.repository.QuartoRepository;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class InternacaoService {

    private static final DateTimeFormatter DATA_BR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final InternacaoRepository internacoes;
    private final PacienteRepository pacientes;
    private final ProfissionalSaudeRepository profissionais;
    private final QuartoRepository quartos;

    public InternacaoService(
            InternacaoRepository internacoes,
            PacienteRepository pacientes,
            ProfissionalSaudeRepository profissionais,
            QuartoRepository quartos) {
        this.internacoes = internacoes;
        this.pacientes = pacientes;
        this.profissionais = profissionais;
        this.quartos = quartos;
    }

    /**
     * Interna o paciente no quarto escolhido.
     * <ul>
     *   <li>o paciente não pode ter outra internação no mesmo período ({@link ConflitoException});</li>
     *   <li>o quarto precisa ter vaga, sem passar da capacidade máxima ({@link QuartoSemVagasException});</li>
     *   <li>a própria internação ocupa a vaga, que só é liberada na alta.</li>
     * </ul>
     */
    public InternacaoResponse internar(InternacaoRequest dados) {
        Paciente paciente = pacientes.findById(dados.pacienteId())
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Paciente " + dados.pacienteId() + " não encontrado."));
        ProfissionalSaude profissional = profissionais.findById(dados.profissionalId())
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Profissional " + dados.profissionalId() + " não encontrado."));
        Quarto quarto = quartos.findById(dados.quartoId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Quarto " + dados.quartoId() + " não encontrado."));
        exigirPacienteSemInternacaoNoPeriodo(paciente, dados.dataEntrada());
        if (!quarto.temVaga()) {
            throw new QuartoSemVagasException(quarto.getNumero(), quarto.getCapacidadeMaxima());
        }
        Internacao internacao = new Internacao(
                paciente, profissional, quarto, dados.dataEntrada(), dados.dataPrevistaAlta(), dados.observacoes());
        return InternacaoResponse.de(internacoes.save(internacao));
    }

    /** Um paciente não pode estar internado duas vezes ao mesmo tempo (nem em quartos diferentes). */
    private void exigirPacienteSemInternacaoNoPeriodo(Paciente paciente, LocalDate dataEntrada) {
        if (dataEntrada == null) {
            return;
        }
        internacoes.findByPacienteIdOrderByDataEntradaDesc(paciente.getId()).stream()
                .filter(existente -> existente.conflitaComEntradaEm(dataEntrada))
                .findFirst()
                .ifPresent(existente -> {
                    throw new ConflitoException(existente.estaAtiva()
                            ? "O paciente " + paciente.getNome() + " já está internado no quarto "
                                    + existente.getQuarto().getNumero() + " desde " + existente.getDataEntrada().format(DATA_BR) + "."
                            : "O paciente " + paciente.getNome() + " esteve internado até "
                                    + existente.getDataEfetivaAlta().format(DATA_BR) + "; a nova entrada não pode ser anterior a essa data.");
                });
    }

    /**
     * Lista as internações, da entrada mais recente para a mais antiga. Todos os filtros são opcionais:
     * {@code ativas=true} mantém só as sem alta; {@code pacienteId} e {@code quartoId} restringem ao paciente/quarto.
     */
    @Transactional(readOnly = true)
    public List<InternacaoResponse> listar(Boolean ativas, Long pacienteId, Long quartoId) {
        Predicate<Internacao> criterio = internacao -> true;
        if (Boolean.TRUE.equals(ativas)) {
            criterio = criterio.and(Internacao::estaAtiva);
        }
        if (pacienteId != null) {
            criterio = criterio.and(internacao -> pacienteId.equals(internacao.getPaciente().getId()));
        }
        if (quartoId != null) {
            criterio = criterio.and(internacao -> quartoId.equals(internacao.getQuarto().getId()));
        }
        return internacoes.findAll().stream()
                .filter(criterio)
                .sorted(Comparator.comparing(Internacao::getDataEntrada).reversed()
                        .thenComparing(Internacao::getId, Comparator.reverseOrder()))
                .map(InternacaoResponse::de)
                .toList();
    }

    /** Histórico de internações do paciente: entrada, saída e quarto de cada uma. */
    @Transactional(readOnly = true)
    public HistoricoInternacoesResponse historico(Long pacienteId) {
        Paciente paciente = pacientes.findById(pacienteId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Paciente " + pacienteId + " não encontrado."));
        return HistoricoInternacoesResponse.de(
                paciente, internacoes.findByPacienteIdOrderByDataEntradaDesc(pacienteId), LocalDate.now());
    }

    @Transactional(readOnly = true)
    public InternacaoResponse buscar(Long id) {
        return InternacaoResponse.de(obter(id));
    }

    public InternacaoResponse atualizar(Long id, InternacaoAtualizacaoRequest dados) {
        Internacao internacao = obter(id);
        internacao.atualizarPrevisao(dados.dataPrevistaAlta(), dados.observacoes());
        return InternacaoResponse.de(internacao);
    }

    public InternacaoResponse darAlta(Long id, LocalDate dataAlta) {
        Internacao internacao = obter(id);
        internacao.darAlta(dataAlta == null ? LocalDate.now() : dataAlta);
        return InternacaoResponse.de(internacao);
    }

    public void excluir(Long id) {
        Internacao internacao = obter(id);
        internacao.liberarQuarto();
        internacoes.delete(internacao);
    }

    private Internacao obter(Long id) {
        return internacoes.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Internação " + id + " não encontrada."));
    }
}
