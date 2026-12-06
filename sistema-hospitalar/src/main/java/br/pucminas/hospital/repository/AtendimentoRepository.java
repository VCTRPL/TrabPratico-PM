package br.pucminas.hospital.repository;

import br.pucminas.hospital.model.Atendimento;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Consulta polimórfica: devolve consultas, emergências e procedimentos cirúrgicos juntos. */
public interface AtendimentoRepository extends JpaRepository<Atendimento, Long> {

    /** Atendimentos do profissional cuja data está no intervalo, usados para checar choques de horário. */
    List<Atendimento> findByProfissionalIdAndDataBetween(Long profissionalId, LocalDate inicio, LocalDate fim);

    List<Atendimento> findByPacienteIdAndDataBetween(Long pacienteId, LocalDate inicio, LocalDate fim);
}
