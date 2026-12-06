package br.pucminas.hospital.repository;

import br.pucminas.hospital.model.Atendimento;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Consulta polimórfica: devolve consultas, emergências e procedimentos cirúrgicos juntos. */
public interface AtendimentoRepository extends JpaRepository<Atendimento, Long> {

    /** Atendimentos do profissional cuja data está no intervalo, usados para checar choques de horário. */
    List<Atendimento> findByProfissionalIdAndDataBetween(Long profissionalId, LocalDate inicio, LocalDate fim);

    List<Atendimento> findByPacienteIdAndDataBetween(Long pacienteId, LocalDate inicio, LocalDate fim);

    /** Apenas os atendimentos tratados pelo endpoint /consultas, em ordem cronológica. */
    @Query("""
            select a from Atendimento a
            where type(a) in (ConsultaRotina, ConsultaEspecializada, AtendimentoEmergencia)
            order by a.data, a.horario
            """)
    List<Atendimento> listarConsultasEEmergencias();
}
