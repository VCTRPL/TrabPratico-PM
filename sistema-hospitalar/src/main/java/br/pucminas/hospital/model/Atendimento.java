package br.pucminas.hospital.model;

import br.pucminas.hospital.exception.RegraNegocioException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Base de todo atendimento do hospital: sempre envolve um paciente, um profissional e um horário marcado.
 * Consultas, atendimentos de emergência e procedimentos cirúrgicos herdam desta classe, o que permite à
 * agenda do profissional consultar todos os atendimentos de uma só vez.
 *
 * <p>Os dados comuns são validados aqui; as regras próprias de cada tipo ficam em {@link #validar()}.
 */
@Entity
@Inheritance(strategy = InheritanceType.JOINED)
public abstract class Atendimento {

    /** Tempo reservado na agenda quando o tipo de atendimento não informa o término. */
    public static final Duration DURACAO_PADRAO = Duration.ofMinutes(30);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "paciente_id", nullable = false)
    private Paciente paciente;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "profissional_id", nullable = false)
    private ProfissionalSaude profissional;

    @Column(nullable = false)
    private LocalDate data;

    @Column(nullable = false)
    private LocalTime horario;

    protected Atendimento() {
    }

    protected Atendimento(Paciente paciente, ProfissionalSaude profissional, LocalDate data, LocalTime horario) {
        if (paciente == null) {
            throw new RegraNegocioException("O atendimento exige um paciente.");
        }
        if (profissional == null) {
            throw new RegraNegocioException("O atendimento exige um profissional responsável.");
        }
        if (data == null || horario == null) {
            throw new RegraNegocioException("O atendimento exige data e horário.");
        }
        this.paciente = paciente;
        this.profissional = profissional;
        this.data = data;
        this.horario = horario;
    }

    /** Valida as regras específicas do tipo de atendimento, lançando {@link RegraNegocioException} se violadas. */
    public abstract void validar();

    /** Indica se o atendimento ainda reserva o horário do profissional. Um atendimento cancelado libera a agenda. */
    public boolean ocupaAgenda() {
        return true;
    }

    public LocalDateTime getInicio() {
        return LocalDateTime.of(data, horario);
    }

    /** Fim do período reservado na agenda. Os tipos que conhecem o término sobrescrevem este método. */
    public LocalDateTime getFim() {
        return getInicio().plus(DURACAO_PADRAO);
    }

    /**
     * Indica se este atendimento ocupa algum instante do período [inicio, fim). Períodos que apenas se
     * encostam (um termina quando o outro começa) não se chocam, e atendimentos cancelados nunca conflitam.
     */
    public boolean conflitaCom(LocalDateTime inicio, LocalDateTime fim) {
        return ocupaAgenda() && getInicio().isBefore(fim) && inicio.isBefore(getFim());
    }

    public boolean ocupaOInstante(LocalDateTime instante) {
        return ocupaAgenda() && !instante.isBefore(getInicio()) && instante.isBefore(getFim());
    }

    protected void remarcar(LocalDate novaData, LocalTime novoHorario) {
        if (novaData == null || novoHorario == null) {
            throw new RegraNegocioException("O atendimento exige data e horário.");
        }
        this.data = novaData;
        this.horario = novoHorario;
    }

    public Long getId() {
        return id;
    }

    public Paciente getPaciente() {
        return paciente;
    }

    public ProfissionalSaude getProfissional() {
        return profissional;
    }

    public LocalDate getData() {
        return data;
    }

    public LocalTime getHorario() {
        return horario;
    }
}
