package br.pucminas.hospital.exception;

/** O profissional não atua na especialidade pedida ou não pode realizar a modalidade do atendimento. */
public class ProfissionalIncompativelException extends RegraNegocioException {

    public ProfissionalIncompativelException(String mensagem) {
        super(mensagem);
    }
}
