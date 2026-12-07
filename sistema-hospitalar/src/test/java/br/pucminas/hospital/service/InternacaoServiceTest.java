package br.pucminas.hospital.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import br.pucminas.hospital.dto.HistoricoInternacoesResponse;
import br.pucminas.hospital.dto.InternacaoRequest;
import br.pucminas.hospital.dto.InternacaoResponse;
import br.pucminas.hospital.dto.OcupacaoQuartosResponse;
import br.pucminas.hospital.dto.QuartoResponse;
import br.pucminas.hospital.exception.ConflitoException;
import br.pucminas.hospital.exception.QuartoSemVagasException;
import br.pucminas.hospital.model.Internacao;
import br.pucminas.hospital.model.MedicoClinicoGeral;
import br.pucminas.hospital.model.Paciente;
import br.pucminas.hospital.model.Quarto;
import br.pucminas.hospital.model.SituacaoQuarto;
import br.pucminas.hospital.model.TipoQuarto;
import br.pucminas.hospital.repository.InternacaoRepository;
import br.pucminas.hospital.repository.PacienteRepository;
import br.pucminas.hospital.repository.ProfissionalSaudeRepository;
import br.pucminas.hospital.repository.QuartoRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/** Regras de internação aplicadas pelo serviço, com os repositórios simulados (sem banco). */
class InternacaoServiceTest {

    private static final LocalDate ENTRADA = LocalDate.of(2027, 3, 1);

    private InternacaoRepository internacoes;
    private QuartoRepository quartos;
    private InternacaoService service;
    private QuartoService quartoService;

    private Paciente maria;
    private Paciente joao;
    private MedicoClinicoGeral medico;
    private Quarto enfermaria101;
    private Quarto uti201;

    /** Internações "gravadas" pelo repositório simulado. */
    private final List<Internacao> gravadas = new ArrayList<>();

    @BeforeEach
    void preparar() {
        internacoes = mock(InternacaoRepository.class);
        quartos = mock(QuartoRepository.class);
        PacienteRepository pacientes = mock(PacienteRepository.class);
        ProfissionalSaudeRepository profissionais = mock(ProfissionalSaudeRepository.class);
        service = new InternacaoService(internacoes, pacientes, profissionais, quartos);
        quartoService = new QuartoService(quartos, internacoes);

        maria = comId(paciente("Maria"), 1L);
        joao = comId(paciente("João"), 2L);
        medico = comId(new MedicoClinicoGeral("Dr. Paulo", "CRM-1", "(31) 1", "paulo@h.com"), 10L);
        enfermaria101 = comId(new Quarto(101, 1, TipoQuarto.ENFERMARIA, 2), 20L);
        uti201 = comId(new Quarto(201, 2, TipoQuarto.UTI, 1), 21L);

        when(pacientes.findById(1L)).thenReturn(Optional.of(maria));
        when(pacientes.findById(2L)).thenReturn(Optional.of(joao));
        when(profissionais.findById(10L)).thenReturn(Optional.of(medico));
        when(quartos.findById(20L)).thenReturn(Optional.of(enfermaria101));
        when(quartos.findById(21L)).thenReturn(Optional.of(uti201));
        when(quartos.findAll()).thenReturn(List.of(enfermaria101, uti201));

        when(internacoes.save(any(Internacao.class))).thenAnswer(chamada -> {
            Internacao internacao = chamada.getArgument(0);
            comId(internacao, 100L + gravadas.size());
            gravadas.add(internacao);
            return internacao;
        });
        when(internacoes.findByPacienteIdOrderByDataEntradaDesc(any())).thenAnswer(chamada -> gravadas.stream()
                .filter(internacao -> internacao.getPaciente().getId().equals(chamada.getArgument(0)))
                .toList());
        when(internacoes.findById(any())).thenAnswer(chamada -> gravadas.stream()
                .filter(internacao -> internacao.getId().equals(chamada.getArgument(0)))
                .findFirst());
    }

    // ---------- Vaga disponível ----------

    @Test
    void internaPacienteEmQuartoComVaga() {
        InternacaoResponse resposta = service.internar(pedido(maria, enfermaria101, ENTRADA));

        assertThat(resposta.ativa()).isTrue();
        assertThat(resposta.quartoNumero()).isEqualTo(101);
        assertThat(enfermaria101.ocupacaoAtual()).isEqualTo(1);
        assertThat(enfermaria101.getSituacao()).isEqualTo(SituacaoQuarto.DISPONIVEL);
    }

    @Test
    void listaApenasQuartosComVagaParaInternacao() {
        service.internar(pedido(maria, uti201, ENTRADA));

        assertThat(quartoService.disponiveisParaInternacao(null)).extracting(QuartoResponse::numero)
                .containsExactly(101);
        assertThat(quartoService.disponiveisParaInternacao(TipoQuarto.UTI)).isEmpty();
    }

    // ---------- Capacidade máxima / exceção ----------

    @Test
    void quartoLotadoLancaQuartoSemVagasExceptionENaoGrava() {
        service.internar(pedido(maria, uti201, ENTRADA));

        assertThatThrownBy(() -> service.internar(pedido(joao, uti201, ENTRADA)))
                .isInstanceOf(QuartoSemVagasException.class)
                .hasMessage("O quarto 201 não possui vagas: capacidade máxima de 1 paciente(s) atingida.");
        assertThat(uti201.ocupacaoAtual()).isEqualTo(1);
        assertThat(gravadas).hasSize(1);
    }

    @Test
    void naoPassaDaCapacidadeMaximaDoQuarto() {
        Paciente ana = comId(paciente("Ana"), 3L);
        service.internar(pedido(maria, enfermaria101, ENTRADA));
        service.internar(pedido(joao, enfermaria101, ENTRADA));

        assertThat(enfermaria101.getSituacao()).isEqualTo(SituacaoQuarto.OCUPADO);
        assertThatThrownBy(() -> new Internacao(ana, medico, enfermaria101, ENTRADA, null, null))
                .isInstanceOf(QuartoSemVagasException.class);
        assertThat(enfermaria101.ocupacaoAtual()).isEqualTo(enfermaria101.getCapacidadeMaxima());
    }

    // ---------- Alta liberando vaga ----------

    @Test
    void altaLiberaVagaParaOutroPaciente() {
        InternacaoResponse internacao = service.internar(pedido(maria, uti201, ENTRADA));

        InternacaoResponse alta = service.darAlta(internacao.id(), ENTRADA.plusDays(3));

        assertThat(alta.ativa()).isFalse();
        assertThat(alta.dataEfetivaAlta()).isEqualTo(ENTRADA.plusDays(3));
        assertThat(uti201.getSituacao()).isEqualTo(SituacaoQuarto.DISPONIVEL);
        assertThat(service.internar(pedido(joao, uti201, ENTRADA.plusDays(3))).ativa()).isTrue();
    }

    // ---------- Internação simultânea ----------

    @Test
    void pacienteNaoPodeTerDuasInternacoesAoMesmoTempo() {
        service.internar(pedido(maria, enfermaria101, ENTRADA));

        assertThatThrownBy(() -> service.internar(pedido(maria, uti201, ENTRADA.plusDays(1))))
                .isInstanceOf(ConflitoException.class)
                .isNotInstanceOf(QuartoSemVagasException.class)
                .hasMessageContaining("já está internado no quarto 101");
        assertThat(uti201.ocupacaoAtual()).as("a segunda internação não ocupa vaga").isZero();
        assertThat(gravadas).hasSize(1);
    }

    @Test
    void novaInternacaoNaoPodeComecarAntesDaAltaAnterior() {
        InternacaoResponse primeira = service.internar(pedido(maria, enfermaria101, ENTRADA));
        service.darAlta(primeira.id(), ENTRADA.plusDays(5));

        assertThatThrownBy(() -> service.internar(pedido(maria, uti201, ENTRADA.plusDays(2))))
                .isInstanceOf(ConflitoException.class)
                .hasMessageContaining("esteve internado até");
    }

    @Test
    void pacientePodeSerInternadoNovamenteDepoisDaAlta() {
        InternacaoResponse primeira = service.internar(pedido(maria, enfermaria101, ENTRADA));
        service.darAlta(primeira.id(), ENTRADA.plusDays(5));

        InternacaoResponse segunda = service.internar(pedido(maria, uti201, ENTRADA.plusDays(5)));

        assertThat(segunda.ativa()).isTrue();
        assertThat(segunda.quartoNumero()).isEqualTo(201);
    }

    @Test
    void pacientesDiferentesPodemSerInternadosAoMesmoTempo() {
        service.internar(pedido(maria, enfermaria101, ENTRADA));
        service.internar(pedido(joao, enfermaria101, ENTRADA));

        assertThat(gravadas).hasSize(2);
    }

    // ---------- Histórico e indicadores ----------

    @Test
    void historicoTrazEntradaSaidaEQuartoDeCadaInternacao() {
        InternacaoResponse primeira = service.internar(pedido(maria, enfermaria101, ENTRADA));
        service.darAlta(primeira.id(), ENTRADA.plusDays(4));
        service.internar(pedido(maria, uti201, ENTRADA.plusDays(10)));
        when(internacoes.findByPacienteIdOrderByDataEntradaDesc(1L))
                .thenReturn(List.of(gravadas.get(1), gravadas.get(0)));

        HistoricoInternacoesResponse historico = service.historico(1L);

        assertThat(historico.totalInternacoes()).isEqualTo(2);
        assertThat(historico.internadoAtualmente()).isTrue();
        assertThat(historico.internacoes()).extracting(HistoricoInternacoesResponse.Item::quartoNumero)
                .containsExactly(201, 101);
        HistoricoInternacoesResponse.Item encerrada = historico.internacoes().get(1);
        assertThat(encerrada.dataEntrada()).isEqualTo(ENTRADA);
        assertThat(encerrada.dataSaida()).isEqualTo(ENTRADA.plusDays(4));
        assertThat(encerrada.dias()).isEqualTo(4);
        assertThat(historico.internacoes().get(0).dataSaida()).isNull();
    }

    @Test
    void indicadoresContamQuartosDisponiveisEOcupados() {
        service.internar(pedido(maria, uti201, ENTRADA));
        service.internar(pedido(joao, enfermaria101, ENTRADA));

        OcupacaoQuartosResponse ocupacao = quartoService.ocupacao();

        assertThat(ocupacao.totalQuartos()).isEqualTo(2);
        assertThat(ocupacao.quartosDisponiveis()).isEqualTo(1);
        assertThat(ocupacao.quartosOcupados()).isEqualTo(1);
        assertThat(ocupacao.capacidadeTotal()).isEqualTo(3);
        assertThat(ocupacao.leitosOcupados()).isEqualTo(2);
        assertThat(ocupacao.leitosLivres()).isEqualTo(1);
        assertThat(ocupacao.taxaOcupacao()).isEqualTo(66.7);
        assertThat(ocupacao.porTipo().get(TipoQuarto.UTI).ocupados()).isEqualTo(1);
        assertThat(ocupacao.porTipo().get(TipoQuarto.ENFERMARIA).leitosLivres()).isEqualTo(1);
    }

    @Test
    void indicadoresSemQuartosNaoDividemPorZero() {
        when(quartos.findAll()).thenReturn(List.of());

        OcupacaoQuartosResponse ocupacao = quartoService.ocupacao();

        assertThat(ocupacao.totalQuartos()).isZero();
        assertThat(ocupacao.quartosDisponiveis()).isZero();
        assertThat(ocupacao.taxaOcupacao()).isZero();
        assertThat(ocupacao.porTipo()).isEmpty();
    }

    private InternacaoRequest pedido(Paciente paciente, Quarto quarto, LocalDate entrada) {
        return new InternacaoRequest(paciente.getId(), medico.getId(), quarto.getId(), entrada, null, null);
    }

    private static Paciente paciente(String nome) {
        return new Paciente(nome, "111.111.111-11", LocalDate.of(1990, 1, 1), "(31) 90000-0000", "Rua A, 1",
                "p@email.com");
    }

    private static <T> T comId(T entidade, Long id) {
        ReflectionTestUtils.setField(entidade, "id", id);
        return entidade;
    }
}
