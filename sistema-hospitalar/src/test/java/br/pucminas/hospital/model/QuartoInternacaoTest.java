package br.pucminas.hospital.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.pucminas.hospital.exception.ConflitoException;
import br.pucminas.hospital.exception.QuartoSemVagasException;
import br.pucminas.hospital.exception.RegraNegocioException;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Regras de vaga e capacidade do quarto, aplicadas pelo próprio modelo ao internar e dar alta. */
class QuartoInternacaoTest {

    private static final LocalDate ENTRADA = LocalDate.of(2027, 3, 1);

    private MedicoClinicoGeral medico;

    @BeforeEach
    void preparar() {
        medico = new MedicoClinicoGeral("Dr. Paulo", "CRM-1", "(31) 1", "paulo@h.com");
    }

    // ---------- Vaga disponível ----------

    @Test
    void quartoNovoTemTodasAsVagasLivres() {
        Quarto quarto = new Quarto(101, 1, TipoQuarto.ENFERMARIA, 3);

        assertThat(quarto.temVaga()).isTrue();
        assertThat(quarto.vagasLivres()).isEqualTo(3);
        assertThat(quarto.ocupacaoAtual()).isZero();
        assertThat(quarto.getSituacao()).isEqualTo(SituacaoQuarto.DISPONIVEL);
    }

    @Test
    void internacaoOcupaUmaVagaEQuartoContinuaDisponivelSeAindaHouverLeito() {
        Quarto quarto = new Quarto(101, 1, TipoQuarto.ENFERMARIA, 2);

        internar(paciente("Maria"), quarto);

        assertThat(quarto.ocupacaoAtual()).isEqualTo(1);
        assertThat(quarto.vagasLivres()).isEqualTo(1);
        assertThat(quarto.temVaga()).isTrue();
        assertThat(quarto.getSituacao()).isEqualTo(SituacaoQuarto.DISPONIVEL);
    }

    // ---------- Capacidade máxima ----------

    @Test
    void quartoFicaOcupadoAoAtingirCapacidadeMaxima() {
        Quarto quarto = new Quarto(101, 1, TipoQuarto.ENFERMARIA, 2);

        internar(paciente("Maria"), quarto);
        internar(paciente("João"), quarto);

        assertThat(quarto.temVaga()).isFalse();
        assertThat(quarto.vagasLivres()).isZero();
        assertThat(quarto.getSituacao()).isEqualTo(SituacaoQuarto.OCUPADO);
    }

    @Test
    void internarEmQuartoLotadoLancaQuartoSemVagasException() {
        Quarto quarto = new Quarto(102, 1, TipoQuarto.UTI, 1);
        internar(paciente("Maria"), quarto);

        assertThatThrownBy(() -> internar(paciente("João"), quarto))
                .isInstanceOf(QuartoSemVagasException.class)
                .isInstanceOf(ConflitoException.class)
                .hasMessageContaining("quarto 102")
                .hasMessageContaining("capacidade máxima de 1");
        assertThat(quarto.ocupacaoAtual()).as("a ocupação não passa da capacidade").isEqualTo(1);
    }

    @Test
    void capacidadeNaoPodeSerReduzidaAbaixoDaOcupacaoAtual() {
        Quarto quarto = new Quarto(101, 1, TipoQuarto.ENFERMARIA, 2);
        internar(paciente("Maria"), quarto);
        internar(paciente("João"), quarto);

        assertThatThrownBy(() -> quarto.atualizarDados(101, 1, TipoQuarto.ENFERMARIA, 1))
                .isInstanceOf(RegraNegocioException.class);
        assertThatCode(() -> quarto.atualizarDados(101, 1, TipoQuarto.ENFERMARIA, 3)).doesNotThrowAnyException();
        assertThat(quarto.getSituacao()).isEqualTo(SituacaoQuarto.DISPONIVEL);
    }

    // ---------- Alta liberando vaga ----------

    @Test
    void altaLiberaAVagaDoQuarto() {
        Quarto quarto = new Quarto(102, 1, TipoQuarto.UTI, 1);
        Internacao internacao = internar(paciente("Maria"), quarto);
        assertThat(quarto.getSituacao()).isEqualTo(SituacaoQuarto.OCUPADO);

        internacao.darAlta(ENTRADA.plusDays(4));

        assertThat(internacao.estaAtiva()).isFalse();
        assertThat(internacao.getDataEfetivaAlta()).isEqualTo(ENTRADA.plusDays(4));
        assertThat(quarto.ocupacaoAtual()).isZero();
        assertThat(quarto.getSituacao()).isEqualTo(SituacaoQuarto.DISPONIVEL);
        assertThatCode(() -> internar(paciente("João"), quarto))
                .as("a vaga liberada pode ser usada por outro paciente")
                .doesNotThrowAnyException();
    }

    @Test
    void altaRepetidaNaoLiberaVagaDuasVezes() {
        Quarto quarto = new Quarto(101, 1, TipoQuarto.ENFERMARIA, 2);
        Internacao primeira = internar(paciente("Maria"), quarto);
        internar(paciente("João"), quarto);
        primeira.darAlta(ENTRADA.plusDays(1));

        assertThatThrownBy(() -> primeira.darAlta(ENTRADA.plusDays(2))).isInstanceOf(RegraNegocioException.class);
        assertThat(quarto.ocupacaoAtual()).isEqualTo(1);
    }

    @Test
    void altaNaoPodeSerAnteriorAEntrada() {
        Quarto quarto = new Quarto(101, 1, TipoQuarto.ENFERMARIA, 1);
        Internacao internacao = internar(paciente("Maria"), quarto);

        assertThatThrownBy(() -> internacao.darAlta(ENTRADA.minusDays(1))).isInstanceOf(RegraNegocioException.class);
        assertThat(internacao.estaAtiva()).isTrue();
        assertThat(quarto.ocupacaoAtual()).isEqualTo(1);
    }

    // ---------- Período da internação (base da regra de internação simultânea) ----------

    @Test
    void internacaoAtivaConflitaComQualquerNovaEntrada() {
        Internacao ativa = internar(paciente("Maria"), new Quarto(101, 1, TipoQuarto.ENFERMARIA, 1));

        assertThat(ativa.conflitaComEntradaEm(ENTRADA.plusDays(10))).isTrue();
        assertThat(ativa.conflitaComEntradaEm(ENTRADA.minusDays(10))).isTrue();
    }

    @Test
    void internacaoEncerradaSoConflitaComEntradaAntesDaAlta() {
        Internacao encerrada = internar(paciente("Maria"), new Quarto(101, 1, TipoQuarto.ENFERMARIA, 1));
        encerrada.darAlta(ENTRADA.plusDays(5));

        assertThat(encerrada.conflitaComEntradaEm(ENTRADA.plusDays(2))).isTrue();
        assertThat(encerrada.conflitaComEntradaEm(ENTRADA.plusDays(5))).as("reinternação no dia da alta").isFalse();
        assertThat(encerrada.conflitaComEntradaEm(ENTRADA.plusDays(6))).isFalse();
    }

    @Test
    void diasDePermanenciaContaAteAAltaOuAteHoje() {
        Internacao internacao = internar(paciente("Maria"), new Quarto(101, 1, TipoQuarto.ENFERMARIA, 1));

        assertThat(internacao.diasDePermanencia(ENTRADA.plusDays(3))).isEqualTo(3);
        internacao.darAlta(ENTRADA.plusDays(7));
        assertThat(internacao.diasDePermanencia(ENTRADA.plusDays(30))).isEqualTo(7);
    }

    private Internacao internar(Paciente paciente, Quarto quarto) {
        return new Internacao(paciente, medico, quarto, ENTRADA, ENTRADA.plusDays(7), null);
    }

    private static Paciente paciente(String nome) {
        return new Paciente(nome, "111.111.111-11", LocalDate.of(1990, 1, 1), "(31) 90000-0000", "Rua A, 1",
                "p@email.com");
    }
}
