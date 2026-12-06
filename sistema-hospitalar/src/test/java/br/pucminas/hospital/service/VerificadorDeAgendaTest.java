package br.pucminas.hospital.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.pucminas.hospital.dto.ProcedimentoRequest;
import br.pucminas.hospital.exception.AtendimentoIndisponivelException;
import br.pucminas.hospital.exception.ProfissionalIncompativelException;
import br.pucminas.hospital.model.Atendimento;
import br.pucminas.hospital.model.Cirurgiao;
import br.pucminas.hospital.model.ConsultaRotina;
import br.pucminas.hospital.model.MedicoClinicoGeral;
import br.pucminas.hospital.model.MedicoEspecialista;
import br.pucminas.hospital.model.Paciente;
import br.pucminas.hospital.model.ProcedimentoCirurgico;
import br.pucminas.hospital.model.SalaCirurgica;
import br.pucminas.hospital.repository.AtendimentoRepository;
import br.pucminas.hospital.repository.PacienteRepository;
import br.pucminas.hospital.repository.ProcedimentoCirurgicoRepository;
import br.pucminas.hospital.repository.ProfissionalSaudeRepository;
import br.pucminas.hospital.repository.SalaCirurgicaRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class VerificadorDeAgendaTest {

    private static final LocalDate DATA = LocalDate.of(2027, 3, 10);

    private AtendimentoRepository atendimentos;
    private ProcedimentoCirurgicoRepository procedimentos;
    private VerificadorDeAgenda agenda;

    private Paciente maria;
    private Paciente joao;
    private MedicoClinicoGeral drPaulo;
    private MedicoClinicoGeral draLucia;
    private Cirurgiao drCarlos;
    private Cirurgiao draBeatriz;
    private SalaCirurgica sala1;
    private SalaCirurgica sala2;

    @BeforeEach
    void preparar() {
        atendimentos = mock(AtendimentoRepository.class);
        procedimentos = mock(ProcedimentoCirurgicoRepository.class);
        agenda = new VerificadorDeAgenda(atendimentos, procedimentos);

        maria = comId(paciente("Maria", "111.111.111-11"), 1L);
        joao = comId(paciente("João", "222.222.222-22"), 2L);
        drPaulo = comId(new MedicoClinicoGeral("Dr. Paulo", "CRM-1", "(31) 1", "paulo@h.com"), 10L);
        draLucia = comId(new MedicoClinicoGeral("Dra. Lúcia", "CRM-2", "(31) 2", "lucia@h.com"), 11L);
        drCarlos = comId(new Cirurgiao("Dr. Carlos", "CRM-3", "(31) 3", "carlos@h.com", "Cardíaca"), 12L);
        draBeatriz = comId(new Cirurgiao("Dra. Beatriz", "CRM-4", "(31) 4", "bia@h.com", "Cardíaca"), 13L);
        sala1 = comId(new SalaCirurgica("Sala 1"), 20L);
        sala2 = comId(new SalaCirurgica("Sala 2"), 21L);
    }

    // ---------- Profissional disponível no horário ----------

    @Test
    void profissionalSemAtendimentosEstaDisponivel() {
        assertThatCode(() -> agenda.exigirDisponibilidade(rotina(maria, drPaulo, 9, 0))).doesNotThrowAnyException();
        assertThat(agenda.estaLivre(drPaulo.getId(), DATA, LocalTime.of(9, 0))).isTrue();
    }

    @Test
    void profissionalComAtendimentoNoMesmoHorarioLancaAtendimentoIndisponivel() {
        jaMarcados(drPaulo, rotina(maria, drPaulo, 9, 0));

        assertThatThrownBy(() -> agenda.exigirDisponibilidade(rotina(joao, drPaulo, 9, 0)))
                .isInstanceOf(AtendimentoIndisponivelException.class)
                .hasMessageContaining("Dr. Paulo");
        assertThat(agenda.estaLivre(drPaulo.getId(), DATA, LocalTime.of(9, 15))).isFalse();
    }

    @Test
    void horarioQueSobrepoeParteDoAtendimentoTambemEhBloqueado() {
        jaMarcados(drPaulo, rotina(maria, drPaulo, 9, 0));

        assertThatThrownBy(() -> agenda.exigirDisponibilidade(rotina(joao, drPaulo, 9, 20)))
                .isInstanceOf(AtendimentoIndisponivelException.class);
    }

    @Test
    void atendimentoQueComecaQuandoOAnteriorTerminaEhPermitido() {
        jaMarcados(drPaulo, rotina(maria, drPaulo, 9, 0));

        assertThatCode(() -> agenda.exigirDisponibilidade(rotina(joao, drPaulo, 9, 30))).doesNotThrowAnyException();
        assertThat(agenda.estaLivre(drPaulo.getId(), DATA, LocalTime.of(9, 30))).isTrue();
    }

    @Test
    void atendimentoCanceladoLiberaOHorario() {
        ConsultaRotina cancelada = rotina(maria, drPaulo, 9, 0);
        cancelada.cancelar();
        jaMarcados(drPaulo, cancelada);

        assertThatCode(() -> agenda.exigirDisponibilidade(rotina(joao, drPaulo, 9, 0))).doesNotThrowAnyException();
    }

    @Test
    void reagendamentoNaoConflitaComOProprioAtendimento() {
        ConsultaRotina consulta = comId(rotina(maria, drPaulo, 9, 0), 100L);
        jaMarcados(drPaulo, consulta);
        jaMarcadosDoPaciente(maria, consulta);

        assertThatCode(() -> agenda.exigirDisponibilidade(consulta)).doesNotThrowAnyException();
    }

    // ---------- Atendimentos simultâneos ----------

    @Test
    void pacienteNaoPodeTerDoisAtendimentosAoMesmoTempo() {
        jaMarcadosDoPaciente(maria, rotina(maria, drPaulo, 9, 0));

        assertThatThrownBy(() -> agenda.exigirDisponibilidade(rotina(maria, draLucia, 9, 15)))
                .isInstanceOf(AtendimentoIndisponivelException.class)
                .hasMessageContaining("Maria");
    }

    @Test
    void atendimentosSimultaneosComProfissionaisEPacientesDiferentesSaoPermitidos() {
        jaMarcados(drPaulo, rotina(maria, drPaulo, 9, 0));
        jaMarcadosDoPaciente(maria, rotina(maria, drPaulo, 9, 0));

        assertThatCode(() -> agenda.exigirDisponibilidade(rotina(joao, draLucia, 9, 0))).doesNotThrowAnyException();
    }

    @Test
    void salaCirurgicaNaoPodeSerReservadaDuasVezesNoMesmoPeriodo() {
        when(procedimentos.findBySalaIdAndDataBetween(eq(sala1.getId()), any(), any()))
                .thenReturn(List.of(cirurgia(maria, drCarlos, sala1, 8, 12)));

        assertThatThrownBy(() -> agenda.exigirDisponibilidade(cirurgia(joao, draBeatriz, sala1, 10, 11)))
                .isInstanceOf(AtendimentoIndisponivelException.class)
                .hasMessageContaining("Sala 1");
    }

    @Test
    void cirurgiasSimultaneasEmSalasDiferentesSaoPermitidas() {
        when(procedimentos.findBySalaIdAndDataBetween(eq(sala1.getId()), any(), any()))
                .thenReturn(List.of(cirurgia(maria, drCarlos, sala1, 8, 12)));

        assertThatCode(() -> agenda.exigirDisponibilidade(cirurgia(joao, draBeatriz, sala2, 10, 11)))
                .doesNotThrowAnyException();
    }

    // ---------- Profissional compatível com a modalidade ----------

    @Test
    void profissionalNaoHabilitadoParaCirurgiaLancaProfissionalIncompativel() {
        ProfissionalSaudeRepository profissionais = mock(ProfissionalSaudeRepository.class);
        ProcedimentoCirurgicoRepository repositorio = mock(ProcedimentoCirurgicoRepository.class);
        MedicoEspecialista cardiologista =
                comId(new MedicoEspecialista("Dra. Ana", "CRM-5", "(31) 5", "ana@h.com", "Cardiologia"), 14L);
        when(profissionais.findById(14L)).thenReturn(Optional.of(cardiologista));
        ProcedimentoCirurgicoService service = new ProcedimentoCirurgicoService(repositorio, profissionais,
                mock(PacienteRepository.class), mock(SalaCirurgicaRepository.class), agenda);

        ProcedimentoRequest pedido = new ProcedimentoRequest(
                maria.getId(), DATA, LocalTime.of(8, 0), null, "Troca de válvula", "Cardíaca", null, null);

        assertThatThrownBy(() -> service.agendar(14L, pedido))
                .isInstanceOf(ProfissionalIncompativelException.class)
                .hasMessage("O profissional Dra. Ana não é habilitado para cirurgia.");
        verify(repositorio, never()).save(any());
    }

    private void jaMarcados(MedicoClinicoGeral profissional, Atendimento... marcados) {
        when(atendimentos.findByProfissionalIdAndDataBetween(eq(profissional.getId()), any(), any()))
                .thenReturn(List.of(marcados));
    }

    private void jaMarcadosDoPaciente(Paciente paciente, Atendimento... marcados) {
        when(atendimentos.findByPacienteIdAndDataBetween(eq(paciente.getId()), any(), any()))
                .thenReturn(List.of(marcados));
    }

    private static ConsultaRotina rotina(Paciente paciente, MedicoClinicoGeral medico, int hora, int minuto) {
        return new ConsultaRotina(paciente, medico, DATA, LocalTime.of(hora, minuto), "Check-up");
    }

    private static ProcedimentoCirurgico cirurgia(
            Paciente paciente, Cirurgiao cirurgiao, SalaCirurgica sala, int horaInicio, int horaFim) {
        return new ProcedimentoCirurgico(cirurgiao, paciente, DATA, LocalTime.of(horaInicio, 0),
                LocalDateTime.of(DATA, LocalTime.of(horaFim, 0)), "Troca de válvula", "Cardíaca", null, sala);
    }

    private static Paciente paciente(String nome, String cpf) {
        return new Paciente(nome, cpf, LocalDate.of(1990, 1, 1), "(31) 90000-0000", "Rua A, 1", "p@email.com");
    }

    private static <T> T comId(T entidade, Long id) {
        ReflectionTestUtils.setField(entidade, "id", id);
        return entidade;
    }
}
