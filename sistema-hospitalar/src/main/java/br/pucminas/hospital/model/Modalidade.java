package br.pucminas.hospital.model;

/** Modalidade de um {@link Atendimento}, usada nos filtros e nos indicadores. */
public enum Modalidade {
    ROTINA,
    ESPECIALIZADA,
    EMERGENCIA,
    CIRURGIA;

    public static Modalidade de(Atendimento atendimento) {
        if (atendimento instanceof ConsultaRotina) {
            return ROTINA;
        }
        if (atendimento instanceof ConsultaEspecializada) {
            return ESPECIALIZADA;
        }
        if (atendimento instanceof AtendimentoEmergencia) {
            return EMERGENCIA;
        }
        if (atendimento instanceof ProcedimentoCirurgico) {
            return CIRURGIA;
        }
        throw new IllegalArgumentException("Modalidade desconhecida: " + atendimento.getClass().getSimpleName());
    }

    public static Modalidade de(TipoConsulta tipo) {
        return valueOf(tipo.name());
    }

    public boolean ehConsulta() {
        return this == ROTINA || this == ESPECIALIZADA;
    }
}
