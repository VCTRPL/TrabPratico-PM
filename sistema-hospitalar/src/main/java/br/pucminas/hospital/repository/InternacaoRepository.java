package br.pucminas.hospital.repository;

import br.pucminas.hospital.model.Internacao;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InternacaoRepository extends JpaRepository<Internacao, Long> {

    /** Todas as internações do paciente, da mais recente para a mais antiga (histórico). */
    List<Internacao> findByPacienteIdOrderByDataEntradaDesc(Long pacienteId);

    boolean existsByQuartoId(Long quartoId);
}
