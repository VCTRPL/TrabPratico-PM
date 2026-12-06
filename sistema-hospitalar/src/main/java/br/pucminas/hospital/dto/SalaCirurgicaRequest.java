package br.pucminas.hospital.dto;

import jakarta.validation.constraints.NotBlank;

public record SalaCirurgicaRequest(@NotBlank(message = "O nome da sala é obrigatório.") String nome) {
}
