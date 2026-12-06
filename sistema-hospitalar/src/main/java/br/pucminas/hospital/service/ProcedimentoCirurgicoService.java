package br.pucminas.hospital.service;

import br.pucminas.hospital.dto.ProcedimentoRequest;
import br.pucminas.hospital.dto.ProcedimentoResponse;
import br.pucminas.hospital.exception.ProfissionalIncompativelException;
import br.pucminas.hospital.exception.RecursoNaoEncontradoException;
import br.pucminas.hospital.exception.RegraNegocioException;
import br.pucminas.hospital.model.Cirurgiao;
import br.pucminas.hospital.model.Paciente;
import br.pucminas.hospital.model.ProcedimentoCirurgico;
import br.pucminas.hospital.model.ProfissionalSaude;
import br.pucminas.hospital.model.SalaCirurgica;
import br.pucminas.hospital.model.StatusProcedimento;
import br.pucminas.hospital.repository.PacienteRepository;
import br.pucminas.hospital.repository.ProcedimentoCirurgicoRepository;
import br.pucminas.hospital.repository.ProfissionalSaudeRepository;
import br.pucminas.hospital.repository.SalaCirurgicaRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ProcedimentoCirurgicoService {

    private final ProcedimentoCirurgicoRepository procedimentos;
    private final ProfissionalSaudeRepository profissionais;
    private final PacienteRepository pacientes;
    private final SalaCirurgicaRepository salas;
    private final VerificadorDeAgenda agenda;

    public ProcedimentoCirurgicoService(
            ProcedimentoCirurgicoRepository procedimentos,
            ProfissionalSaudeRepository profissionais,
            PacienteRepository pacientes,
            SalaCirurgicaRepository salas,
            VerificadorDeAgenda agenda) {
        this.procedimentos = procedimentos;
        this.profissionais = profissionais;
        this.pacientes = pacientes;
        this.salas = salas;
        this.agenda = agenda;
    }

    /** A sala é opcional; quando informada, fica reservada do início ao término previsto da cirurgia. */
    public ProcedimentoResponse agendar(Long cirurgiaoId, ProcedimentoRequest dados) {
        ProfissionalSaude profissional = obterProfissional(cirurgiaoId);
        if (!(profissional instanceof Cirurgiao cirurgiao)) {
            throw new ProfissionalIncompativelException(
                    "O profissional " + profissional.getNome() + " não é habilitado para cirurgia.");
        }
        Paciente paciente = pacientes.findById(dados.pacienteId())
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Paciente " + dados.pacienteId() + " não encontrado."));
        SalaCirurgica sala = dados.salaId() == null ? null : salas.findById(dados.salaId())
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Sala cirúrgica " + dados.salaId() + " não encontrada."));
        ProcedimentoCirurgico procedimento = new ProcedimentoCirurgico(
                cirurgiao,
                paciente,
                dados.data(),
                dados.horario(),
                dados.terminoPrevisto(),
                dados.descricao(),
                dados.tipoCirurgia(),
                dados.observacoesPreOperatorias(),
                sala);
        agenda.exigirDisponibilidade(procedimento);
        return ProcedimentoResponse.de(procedimentos.save(procedimento));
    }

    /** Procedimentos do cirurgião em ordem cronológica, opcionalmente filtrados por status. */
    @Transactional(readOnly = true)
    public List<ProcedimentoResponse> listarDoCirurgiao(Long cirurgiaoId, StatusProcedimento status) {
        obterCirurgiao(cirurgiaoId);
        return procedimentos.findByProfissionalIdOrderByDataAscHorarioAsc(cirurgiaoId).stream()
                .filter(procedimento -> status == null || procedimento.getStatus() == status)
                .map(ProcedimentoResponse::de)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProcedimentoResponse buscar(Long id) {
        return ProcedimentoResponse.de(obter(id));
    }

    public ProcedimentoResponse iniciar(Long id) {
        ProcedimentoCirurgico procedimento = obter(id);
        procedimento.iniciar(LocalDateTime.now());
        return ProcedimentoResponse.de(procedimento);
    }

    public ProcedimentoResponse concluir(Long id, String observacoesPosOperatorias) {
        ProcedimentoCirurgico procedimento = obter(id);
        procedimento.concluir(LocalDateTime.now(), observacoesPosOperatorias);
        return ProcedimentoResponse.de(procedimento);
    }

    public ProcedimentoResponse cancelar(Long id) {
        ProcedimentoCirurgico procedimento = obter(id);
        procedimento.cancelar();
        return ProcedimentoResponse.de(procedimento);
    }

    private ProfissionalSaude obterProfissional(Long id) {
        return profissionais.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Profissional " + id + " não encontrado."));
    }

    private Cirurgiao obterCirurgiao(Long id) {
        if (!(obterProfissional(id) instanceof Cirurgiao cirurgiao)) {
            throw new RegraNegocioException("Apenas cirurgiões possuem procedimentos cirúrgicos.");
        }
        return cirurgiao;
    }

    private ProcedimentoCirurgico obter(Long id) {
        return procedimentos.findById(id).orElseThrow(
                () -> new RecursoNaoEncontradoException("Procedimento cirúrgico " + id + " não encontrado."));
    }
}
