package br.pucminas.hospital.repository;

import br.pucminas.hospital.model.SalaCirurgica;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SalaCirurgicaRepository extends JpaRepository<SalaCirurgica, Long> {

    boolean existsByNomeIgnoreCase(String nome);

    List<SalaCirurgica> findAllByOrderByNomeAsc();
}
