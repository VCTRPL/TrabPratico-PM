package br.pucminas.hospital.exception;

/** O quarto escolhido para a internação já atingiu a capacidade máxima (RN4/RN5). Resulta em 409. */
public class QuartoSemVagasException extends ConflitoException {

    public QuartoSemVagasException(int numeroQuarto, int capacidadeMaxima) {
        super("O quarto " + numeroQuarto + " não possui vagas: capacidade máxima de "
                + capacidadeMaxima + " paciente(s) atingida.");
    }
}
