package br.pucminas.hospital.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.pucminas.hospital.exception.ProfissionalIncompativelException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class CompatibilidadeProfissionalTest {

    private static final LocalDate DATA = LocalDate.of(2027, 3, 10);
    private static final LocalTime HORARIO = LocalTime.of(9, 0);

    private final Paciente paciente = new Paciente(
            "Maria Souza", "111.111.111-11", LocalDate.of(1985, 3, 12), "(31) 90000-0001", "Rua A, 10", "maria@email.com");
    private final MedicoClinicoGeral clinico = new MedicoClinicoGeral("Dr. Paulo", "CRM-1", "(31) 1", "paulo@h.com");
    private final MedicoEspecialista cardiologista =
            new MedicoEspecialista("Dra. Ana", "CRM-2", "(31) 2", "ana@h.com", "Cardiologia");
    private final Cirurgiao cirurgiao = new Cirurgiao("Dr. Carlos", "CRM-3", "(31) 3", "carlos@h.com", "Cardíaca");

    @Test
    void especialistaDaAreaPedidaAtendeConsultaEspecializada() {
        assertThatCode(() -> new ConsultaEspecializada(paciente, cardiologista, DATA, HORARIO, "cardiologia"))
                .doesNotThrowAnyException();
    }

    @Test
    void especialidadeDiferenteDaAreaDoProfissionalLancaExcecao() {
        assertThatThrownBy(() -> new ConsultaEspecializada(paciente, cardiologista, DATA, HORARIO, "Ortopedia"))
                .isInstanceOf(ProfissionalIncompativelException.class)
                .hasMessageContaining("Cardiologia")
                .hasMessageContaining("Ortopedia");
    }

    @Test
    void clinicoGeralNaoAtendeConsultaEspecializada() {
        assertThatThrownBy(() -> new ConsultaEspecializada(paciente, clinico, DATA, HORARIO, "Clínica Geral"))
                .isInstanceOf(ProfissionalIncompativelException.class);
    }

    @Test
    void consultaDeRotinaExigeClinicoGeral() {
        assertThatCode(() -> new ConsultaRotina(paciente, clinico, DATA, HORARIO, "Check-up"))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> new ConsultaRotina(paciente, cardiologista, DATA, HORARIO, "Check-up"))
                .isInstanceOf(ProfissionalIncompativelException.class);
    }

    @Test
    void cirurgiaoDaAreaPedidaRealizaACirurgia() {
        assertThatCode(() -> cirurgia("cardiaca")).doesNotThrowAnyException();
    }

    @Test
    void tipoDeCirurgiaForaDaAreaDoCirurgiaoLancaExcecao() {
        assertThatThrownBy(() -> cirurgia("Ortopédica"))
                .isInstanceOf(ProfissionalIncompativelException.class)
                .hasMessageContaining("Cardíaca");
    }

    @Test
    void periodoDoAtendimentoUsaDuracaoPadraoOuTerminoPrevisto() {
        ConsultaRotina consulta = new ConsultaRotina(paciente, clinico, DATA, HORARIO, "Check-up");
        assertThat(consulta.getFim()).isEqualTo(LocalDateTime.of(DATA, LocalTime.of(9, 30)));

        assertThat(cirurgia("Cardíaca").getFim()).isEqualTo(LocalDateTime.of(DATA, LocalTime.of(12, 0)));
    }

    @Test
    void periodosQueSeSobrepoemConflitamEOsQueSoSeEncostamNao() {
        ConsultaRotina consulta = new ConsultaRotina(paciente, clinico, DATA, HORARIO, "Check-up");

        assertThat(consulta.conflitaCom(em(9, 15), em(9, 45))).isTrue();
        assertThat(consulta.conflitaCom(em(8, 30), em(9, 0))).isFalse();
        assertThat(consulta.conflitaCom(em(9, 30), em(10, 0))).isFalse();
    }

    @Test
    void atendimentoCanceladoNaoConflita() {
        ConsultaRotina consulta = new ConsultaRotina(paciente, clinico, DATA, HORARIO, "Check-up");
        consulta.cancelar();

        assertThat(consulta.conflitaCom(em(9, 0), em(9, 30))).isFalse();
    }

    private ProcedimentoCirurgico cirurgia(String tipo) {
        return new ProcedimentoCirurgico(cirurgiao, paciente, DATA, LocalTime.of(8, 0), em(12, 0),
                "Troca de válvula mitral", tipo, null, null);
    }

    private static LocalDateTime em(int hora, int minuto) {
        return LocalDateTime.of(DATA, LocalTime.of(hora, minuto));
    }
}
