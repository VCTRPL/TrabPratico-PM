package br.pucminas.hospital.controller;

import br.pucminas.hospital.dto.SalaCirurgicaRequest;
import br.pucminas.hospital.dto.SalaCirurgicaResponse;
import br.pucminas.hospital.service.SalaCirurgicaService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/salas-cirurgicas")
public class SalaCirurgicaController {

    private final SalaCirurgicaService service;

    public SalaCirurgicaController(SalaCirurgicaService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SalaCirurgicaResponse criar(@Valid @RequestBody SalaCirurgicaRequest dados) {
        return service.criar(dados);
    }

    @GetMapping
    public List<SalaCirurgicaResponse> listar() {
        return service.listar();
    }
}
