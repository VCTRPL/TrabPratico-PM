package br.pucminas.hospital.service;

import br.pucminas.hospital.model.Atendimento;
import br.pucminas.hospital.model.AtendimentoEmergencia;
import br.pucminas.hospital.model.Consulta;
import br.pucminas.hospital.model.Modalidade;
import br.pucminas.hospital.model.ProcedimentoCirurgico;
import br.pucminas.hospital.model.SituacaoConsulta;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Critérios reutilizáveis sobre atendimentos, montados com as interfaces funcionais do Java:
 * <ul>
 *   <li>{@link Predicate} para filtrar, combináveis com {@code and}, {@code or} e {@code negate};</li>
 *   <li>{@link Comparator} para ordenar;</li>
 *   <li>{@link Function} para extrair a chave usada nos agrupamentos dos indicadores.</li>
 * </ul>
 * Assim um único {@link FiltroDeAtendimentos#filtrar(Predicate)} atende a todos os filtros, em vez de um
 * método para cada combinação.
 */
public final class CriteriosDeAtendimento {

    /** Extrai a modalidade (rotina, especializada, emergência ou cirurgia). */
    public static final Function<Atendimento, Modalidade> MODALIDADE = Modalidade::de;

    /** Extrai o nome da situação atual, qualquer que seja o enum de situação do tipo de atendimento. */
    public static final Function<Atendimento, String> SITUACAO = CriteriosDeAtendimento::situacaoDe;

    /** Ordem cronológica: data e horário de início, depois o id. */
    public static final Comparator<Atendimento> CRONOLOGICA = Comparator
            .comparing(Atendimento::getInicio)
            .thenComparing(Atendimento::getId, Comparator.nullsLast(Comparator.naturalOrder()));

    /** Emergências da mais grave para a menos grave (CRITICA → BAIXA); empates por ordem de chegada. */
    public static final Comparator<AtendimentoEmergencia> POR_PRIORIDADE = Comparator
            .comparing(AtendimentoEmergencia::getPrioridade, Comparator.reverseOrder())
            .thenComparing(CRONOLOGICA);

    private CriteriosDeAtendimento() {
    }

    public static Predicate<Atendimento> todos() {
        return atendimento -> true;
    }

    public static Predicate<Atendimento> doPaciente(Long pacienteId) {
        return atendimento -> Objects.equals(atendimento.getPaciente().getId(), pacienteId);
    }

    public static Predicate<Atendimento> doProfissional(Long profissionalId) {
        return atendimento -> Objects.equals(atendimento.getProfissional().getId(), profissionalId);
    }

    public static Predicate<Atendimento> daModalidade(Collection<Modalidade> modalidades) {
        Set<Modalidade> aceitas = modalidades.isEmpty() ? EnumSet.noneOf(Modalidade.class) : EnumSet.copyOf(modalidades);
        return atendimento -> aceitas.contains(MODALIDADE.apply(atendimento));
    }

    public static Predicate<Atendimento> daModalidade(Modalidade primeira, Modalidade... outras) {
        return daModalidade(EnumSet.of(primeira, outras));
    }

    /** Consultas de rotina e especializadas. */
    public static Predicate<Atendimento> ehConsulta() {
        return atendimento -> atendimento instanceof Consulta;
    }

    /** Compara o nome da situação ignorando maiúsculas e minúsculas, para qualquer modalidade. */
    public static Predicate<Atendimento> naSituacao(String situacao) {
        String buscada = situacao.trim().toUpperCase(Locale.ROOT);
        return atendimento -> buscada.equals(SITUACAO.apply(atendimento));
    }

    /** Consulta já realizada, isto é, na situação CONCLUIDA. */
    public static Predicate<Atendimento> consultaRealizada() {
        return atendimento -> atendimento instanceof Consulta consulta
                && consulta.getSituacao() == SituacaoConsulta.CONCLUIDA;
    }

    /** Atendimentos cancelados (consulta CANCELADA ou cirurgia CANCELADO). */
    public static Predicate<Atendimento> cancelado() {
        return atendimento -> {
            String situacao = SITUACAO.apply(atendimento);
            return "CANCELADA".equals(situacao) || "CANCELADO".equals(situacao);
        };
    }

    /** Data do atendimento entre {@code inicio} e {@code fim}, inclusive; um limite nulo fica em aberto. */
    public static Predicate<Atendimento> noPeriodo(LocalDate inicio, LocalDate fim) {
        return atendimento -> (inicio == null || !atendimento.getData().isBefore(inicio))
                && (fim == null || !atendimento.getData().isAfter(fim));
    }

    static String situacaoDe(Atendimento atendimento) {
        if (atendimento instanceof Consulta consulta) {
            return consulta.getSituacao().name();
        }
        if (atendimento instanceof AtendimentoEmergencia emergencia) {
            return emergencia.getSituacao().name();
        }
        if (atendimento instanceof ProcedimentoCirurgico procedimento) {
            return procedimento.getStatus().name();
        }
        return null;
    }
}
