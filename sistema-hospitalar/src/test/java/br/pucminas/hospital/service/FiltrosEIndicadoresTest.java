package br.pucminas.hospital.service;

import static br.pucminas.hospital.service.CriteriosDeAtendimento.cancelado;
import static br.pucminas.hospital.service.CriteriosDeAtendimento.consultaRealizada;
import static br.pucminas.hospital.service.CriteriosDeAtendimento.daModalidade;
import static br.pucminas.hospital.service.CriteriosDeAtendimento.doPaciente;
import static br.pucminas.hospital.service.CriteriosDeAtendimento.doProfissional;
import static br.pucminas.hospital.service.CriteriosDeAtendimento.naSituacao;
import static br.pucminas.hospital.service.CriteriosDeAtendimento.noPeriodo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import br.pucminas.hospital.dto.ConsultasRealizadasResponse;
import br.pucminas.hospital.dto.IndicadorProfissionalResponse;
import br.pucminas.hospital.exception.RegraNegocioException;
import br.pucminas.hospital.model.Atendimento;
import br.pucminas.hospital.model.AtendimentoEmergencia;
import br.pucminas.hospital.model.Cirurgiao;
import br.pucminas.hospital.model.ConsultaEspecializada;
import br.pucminas.hospital.model.ConsultaRotina;
import br.pucminas.hospital.model.MedicoClinicoGeral;
import br.pucminas.hospital.model.MedicoEspecialista;
import br.pucminas.hospital.model.Modalidade;
import br.pucminas.hospital.model.Paciente;
import br.pucminas.hospital.model.PrioridadeEmergencia;
import br.pucminas.hospital.model.ProcedimentoCirurgico;
import br.pucminas.hospital.model.SalaCirurgica;
import br.pucminas.hospital.model.SituacaoConsulta;
import br.pucminas.hospital.model.SituacaoEmergencia;
import br.pucminas.hospital.repository.AtendimentoRepository;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class FiltrosEIndicadoresTest {

    private static final LocalDate DIA_1 = LocalDate.of(2027, 3, 10);
    private static final LocalDate DIA_2 = LocalDate.of(2027, 3, 11);
    private static final LocalDate FORA = LocalDate.of(2027, 4, 20);

    private AtendimentoRepository repositorio;
    private FiltroDeAtendimentos filtro;
    private IndicadorService indicadores;

    private Paciente maria;
    private Paciente joao;
    private MedicoClinicoGeral drPaulo;
    private MedicoEspecialista draLucia;
    private Cirurgiao drCarlos;

    private ConsultaRotina rotinaRealizada;
    private ConsultaRotina rotinaCancelada;
    private ConsultaRotina rotinaForaDoPeriodo;
    private ConsultaEspecializada especializadaRealizada;
    private AtendimentoEmergencia emergenciaBaixa;
    private AtendimentoEmergencia emergenciaCritica;
    private AtendimentoEmergencia emergenciaCriticaMaisTarde;
    private ProcedimentoCirurgico cirurgia;

    @BeforeEach
    void preparar() {
        maria = comId(paciente("Maria", "111.111.111-11"), 1L);
        joao = comId(paciente("João", "222.222.222-22"), 2L);
        drPaulo = comId(new MedicoClinicoGeral("Dr. Paulo", "CRM-1", "(31) 1", "paulo@h.com"), 10L);
        draLucia = comId(new MedicoEspecialista("Dra. Lúcia", "CRM-2", "(31) 2", "lucia@h.com", "Cardiologia"), 11L);
        drCarlos = comId(new Cirurgiao("Dr. Carlos", "CRM-3", "(31) 3", "carlos@h.com", "Cardíaca"), 12L);

        rotinaRealizada = comId(new ConsultaRotina(maria, drPaulo, DIA_1, LocalTime.of(9, 0), "Check-up"), 100L);
        concluir(rotinaRealizada);
        rotinaCancelada = comId(new ConsultaRotina(joao, drPaulo, DIA_1, LocalTime.of(10, 0), "Retorno"), 101L);
        rotinaCancelada.cancelar();
        rotinaForaDoPeriodo = comId(new ConsultaRotina(maria, drPaulo, FORA, LocalTime.of(9, 0), "Check-up"), 102L);
        concluir(rotinaForaDoPeriodo);
        especializadaRealizada = comId(
                new ConsultaEspecializada(joao, draLucia, DIA_2, LocalTime.of(14, 0), "Cardiologia"), 103L);
        concluir(especializadaRealizada);

        emergenciaBaixa = comId(emergencia(maria, LocalTime.of(8, 0), PrioridadeEmergencia.BAIXA), 104L);
        emergenciaCriticaMaisTarde = comId(emergencia(joao, LocalTime.of(11, 0), PrioridadeEmergencia.CRITICA), 105L);
        emergenciaCritica = comId(emergencia(maria, LocalTime.of(9, 30), PrioridadeEmergencia.CRITICA), 106L);
        emergenciaCritica.alterarSituacao(SituacaoEmergencia.INICIADO);

        cirurgia = comId(new ProcedimentoCirurgico(drCarlos, maria, DIA_2, LocalTime.of(7, 0),
                DIA_2.atTime(9, 0), "Ponte de safena", "Cardíaca", "Jejum",
                comId(new SalaCirurgica("Sala 1"), 20L)), 107L);

        repositorio = mock(AtendimentoRepository.class);
        when(repositorio.findAll()).thenReturn(List.of(
                cirurgia, emergenciaBaixa, rotinaCancelada, especializadaRealizada, rotinaForaDoPeriodo,
                emergenciaCriticaMaisTarde, rotinaRealizada, emergenciaCritica));
        filtro = new FiltroDeAtendimentos(repositorio);
        indicadores = new IndicadorService(filtro);
    }

    // ---------- Filtro genérico com Predicate ----------

    @Test
    void filtraAtendimentosDeUmPaciente() {
        assertThat(filtro.filtrar(doPaciente(maria.getId())))
                .allMatch(a -> a.getPaciente().getId().equals(maria.getId()))
                .contains(rotinaRealizada, emergenciaBaixa, cirurgia)
                .doesNotContain(rotinaCancelada, especializadaRealizada);
    }

    @Test
    void filtraConsultasDeUmProfissional() {
        assertThat(filtro.filtrar(doProfissional(drPaulo.getId()).and(daModalidade(Modalidade.ROTINA))))
                .containsExactly(rotinaRealizada, rotinaCancelada, rotinaForaDoPeriodo);
    }

    @Test
    void filtraAtendimentosPorSituacaoSemDiferenciarMaiusculas() {
        assertThat(filtro.filtrar(naSituacao("cancelada"))).containsExactly(rotinaCancelada);
        assertThat(filtro.filtrar(naSituacao("AGUARDANDO")))
                .containsExactlyInAnyOrder(emergenciaBaixa, emergenciaCriticaMaisTarde);
    }

    @Test
    void combinaCriteriosComAndENegate() {
        List<Atendimento> resultado = filtro.filtrar(
                daModalidade(Modalidade.ROTINA, Modalidade.ESPECIALIZADA)
                        .and(cancelado().negate())
                        .and(noPeriodo(DIA_1, DIA_2)));

        assertThat(resultado).containsExactly(rotinaRealizada, especializadaRealizada);
    }

    @Test
    void periodoComLimiteAbertoAceitaTudoDaquelaPonta() {
        assertThat(filtro.filtrar(noPeriodo(null, DIA_1)))
                .allMatch(a -> !a.getData().isAfter(DIA_1))
                .contains(rotinaRealizada, emergenciaBaixa)
                .doesNotContain(especializadaRealizada, rotinaForaDoPeriodo);
    }

    @Test
    void resultadoSaiEmOrdemCronologica() {
        assertThat(filtro.filtrar(a -> true))
                .isSortedAccordingTo(CriteriosDeAtendimento.CRONOLOGICA)
                .first().isEqualTo(emergenciaBaixa);
    }

    @Test
    void consultaRealizadaSoAceitaConsultasConcluidas() {
        assertThat(filtro.filtrar(consultaRealizada()))
                .containsExactly(rotinaRealizada, especializadaRealizada, rotinaForaDoPeriodo);
    }

    // ---------- Emergências por prioridade (Comparator) ----------

    @Test
    void emergenciasSaemDaMaisGraveParaAMenosGraveEDepoisPorHorario() {
        assertThat(filtro.emergenciasPorPrioridade(a -> true))
                .containsExactly(emergenciaCritica, emergenciaCriticaMaisTarde, emergenciaBaixa);
    }

    @Test
    void filaDeEmergenciasRespeitaOCriterio() {
        assertThat(filtro.emergenciasPorPrioridade(naSituacao("AGUARDANDO")))
                .containsExactly(emergenciaCriticaMaisTarde, emergenciaBaixa);
    }

    // ---------- Indicadores ----------

    @Test
    void contaConsultasRealizadasNoPeriodoPorModalidadeEPorDia() {
        ConsultasRealizadasResponse resposta = indicadores.consultasRealizadas(DIA_1, DIA_2);

        assertThat(resposta.total()).isEqualTo(2);
        assertThat(resposta.porModalidade())
                .containsEntry(Modalidade.ROTINA, 1L)
                .containsEntry(Modalidade.ESPECIALIZADA, 1L)
                .doesNotContainKey(Modalidade.CIRURGIA);
        assertThat(resposta.porDia()).containsExactly(Map.entry(DIA_1, 1L), Map.entry(DIA_2, 1L));
    }

    @Test
    void consultasRealizadasExigePeriodoValido() {
        assertThatThrownBy(() -> indicadores.consultasRealizadas(DIA_2, DIA_1))
                .isInstanceOf(RegraNegocioException.class);
        assertThatThrownBy(() -> indicadores.consultasRealizadas(null, DIA_1))
                .isInstanceOf(RegraNegocioException.class);
    }

    @Test
    void contaAtendimentosPorModalidadeSemOsCancelados() {
        assertThat(indicadores.atendimentosPorModalidade(DIA_1, DIA_2))
                .containsEntry(Modalidade.ROTINA, 1L)
                .containsEntry(Modalidade.ESPECIALIZADA, 1L)
                .containsEntry(Modalidade.EMERGENCIA, 3L)
                .containsEntry(Modalidade.CIRURGIA, 1L);
    }

    @Test
    void modalidadeSemAtendimentoApareceComZero() {
        assertThat(indicadores.atendimentosPorModalidade(FORA, FORA))
                .containsEntry(Modalidade.ROTINA, 1L)
                .containsEntry(Modalidade.CIRURGIA, 0L)
                .hasSize(Modalidade.values().length);
    }

    @Test
    void agrupaAtendimentosPorProfissionalDoMaiorParaOMenor() {
        List<IndicadorProfissionalResponse> resposta = indicadores.atendimentosPorProfissional(null, null);

        assertThat(resposta).extracting(IndicadorProfissionalResponse::profissionalNome)
                .first().isEqualTo("Dr. Paulo");
        IndicadorProfissionalResponse paulo = resposta.get(0);
        assertThat(paulo.total()).isEqualTo(5);
        assertThat(paulo.porModalidade())
                .containsEntry(Modalidade.ROTINA, 2L)
                .containsEntry(Modalidade.EMERGENCIA, 3L);
        assertThat(resposta).extracting(IndicadorProfissionalResponse::total)
                .isSortedAccordingTo((a, b) -> Long.compare(b, a));
    }

    // ---------- Auxiliares ----------

    private AtendimentoEmergencia emergencia(Paciente paciente, LocalTime horario, PrioridadeEmergencia prioridade) {
        return new AtendimentoEmergencia(paciente, drPaulo, DIA_1, horario, "Dor", prioridade);
    }

    private static void concluir(br.pucminas.hospital.model.Consulta consulta) {
        consulta.alterarSituacao(SituacaoConsulta.EM_ATENDIMENTO);
        consulta.alterarSituacao(SituacaoConsulta.CONCLUIDA);
    }

    private static Paciente paciente(String nome, String cpf) {
        return new Paciente(nome, cpf, LocalDate.of(1990, 1, 1), "(31) 90000-0000", "Rua A, 1", "p@email.com");
    }

    private static <T> T comId(T entidade, Long id) {
        ReflectionTestUtils.setField(entidade, "id", id);
        return entidade;
    }
}
