package br.pucminas.hospital.service;

import br.pucminas.hospital.dto.SalaCirurgicaRequest;
import br.pucminas.hospital.dto.SalaCirurgicaResponse;
import br.pucminas.hospital.exception.ConflitoException;
import br.pucminas.hospital.model.SalaCirurgica;
import br.pucminas.hospital.repository.SalaCirurgicaRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class SalaCirurgicaService {

    private final SalaCirurgicaRepository salas;

    public SalaCirurgicaService(SalaCirurgicaRepository salas) {
        this.salas = salas;
    }

    public SalaCirurgicaResponse criar(SalaCirurgicaRequest dados) {
        if (salas.existsByNomeIgnoreCase(dados.nome().trim())) {
            throw new ConflitoException("Já existe uma sala cirúrgica com este nome.");
        }
        return SalaCirurgicaResponse.de(salas.save(new SalaCirurgica(dados.nome())));
    }

    @Transactional(readOnly = true)
    public List<SalaCirurgicaResponse> listar() {
        return salas.findAllByOrderByNomeAsc().stream().map(SalaCirurgicaResponse::de).toList();
    }
}
